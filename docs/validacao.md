# Validação e limitações conhecidas

## Suíte automatizada

Requer Java 21. A execução padrão usa H2 em parte dos testes:

```powershell
.\mvnw.cmd test
```

Para a suíte completa com PostgreSQL 16 em Docker:

```powershell
$env:SERVICEHUB_TESTCONTAINERS = "true"
$env:SERVICEHUB_REQUIRE_POSTGRES = "true"
.\mvnw.cmd clean verify
```

Sem Docker, use um PostgreSQL exclusivo de teste e inicialmente vazio:

```powershell
$env:SERVICEHUB_TEST_DB_URL = "jdbc:postgresql://localhost:55432/servicehub_test"
$env:SERVICEHUB_TEST_DB_USER = "servicehub_test"
$env:SERVICEHUB_TEST_DB_PASSWORD = "<senha-de-teste>"
$env:SERVICEHUB_REQUIRE_POSTGRES = "true"
.\mvnw.cmd clean verify
```

Os testes criam tabelas no schema `public` e schemas isolados de comparação.
Nunca use um banco com dados reais. Sem banco externo ou Testcontainers, os testes
exclusivos de PostgreSQL são ignorados; `SERVICEHUB_REQUIRE_POSTGRES=true` impede
que a falta do banco passe silenciosamente na validação completa.
Os relatórios JUnit ficam em `target/surefire-reports`.

## Cobertura verificada

- Schema: colunas, defaults, constraints, índices e comentários das quatro tabelas
  centrais comparados com o SQL de referência integral.
- Migração: dados legados, vínculos, preços, documentos e recuperação após conflitos.
- Negócio: contratação, preço histórico, estados, autoria, avaliação única e exclusão lógica.
- Concorrência: transações reais disputando o bloqueio da mesma ordem; paginação sem N+1.
- Segurança: perfis, propriedade, conta inativa, papéis do JWT e rejeição do token antigo.
- Identidade: trocar e reutilizar e-mail não transfere o token para outra conta.
- HTTP: status e headers preservados, ProblemDetail, CORS e limites do corpo.
- Transporte: HTTP real para corpos com tamanho conhecido e chunked, exigindo `413` correlacionado.
- Operação: Actuator restrito, métricas após commit/rollback, correlação e privacidade dos logs.

## Smoke test

Com a API de demonstração em execução:

```powershell
python scripts/smoke_test.py --base-url http://localhost:8090 --expected-version 1.2.3 --write --cors-origin http://localhost:5173 --report target/smoke-test.json
```

O script valida saúde, versão, OpenAPI, Swagger, correlação e CORS, e executa
15 passos de cadastro, login, publicação, contratação, transições e avaliação.
Também verifica avaliação única, desativação e rejeição de token de conta inativa.

`--write` cria dados fictícios e não representa limpeza completa do banco.
O relatório não guarda senhas, tokens ou corpos das respostas. Sem `--write`,
somente as verificações de leitura são executadas. Use a versão efetiva da imagem
publicada em `--expected-version` ao testar outro ambiente.

## Evidências e estado da entrega

Os [relatórios históricos](evidencias/README.md) registram a validação anterior da
versão 1.2.0. Seus horários, hashes e nomes de testes originais foram preservados.
Eles não comprovam as mudanças da versão 1.2.1.

Em 30/11/2026, o mantenedor informou aprovação de todos os testes manuais do
roteiro de publicação. Uma consulta externa confirmou saúde `UP`, versão `1.2.0`,
Swagger disponível e proteção de acesso sem token no serviço do Render.

Em 30/11/2026, `clean verify` da revisão local 1.2.1 passou com **109 testes,
zero falhas, erros ou testes ignorados**, usando PostgreSQL 18.6 temporário.
O JAR no perfil `prod` passou pelos 15 passos do smoke test, GraphQL autenticado,
métricas e detalhes de saúde ADMIN e verificação de ausência das credenciais
geradas nos logs. A dependência e as classes sem uso também estavam ausentes do JAR.

O [relatório dessa execução](evidencias/2026-11-30-validacao-local.json) registra
versão, horário, ambiente, contagens e SHA-256 do JAR. A revisão foi testada com
alterações locais sobre `f24e403`, antes do commit de entrega. Não foi executado
Docker nessa validação local. Os jobs do commit correspondente devem comprovar
os testes em PostgreSQL 16, a imagem Docker e sua publicação. A promoção no
Render e a tag final são etapas separadas.

Para a revisão 1.2.2, `ApiContractIntegrationTest` passou com **6 testes e zero
falhas** em container Maven, usando o perfil de teste com H2. Isso cobre o
cadastro e login com a senha da bancada; não substitui `clean verify` com
PostgreSQL nem a execução completa dos 15 passos antes da promoção.

Na revisão 1.2.3, a suíte executou **109 testes: zero falhas, zero erros e 9
ignorados**, com H2. O novo teste de contrato cobriu as rotas e os erros da
bancada. `docker compose config` também foi validado com um `.env` vazio; a
execução dos containers e do ciclo no navegador depende de acesso ao Docker
Engine e ainda precisa ser feita em um computador com Docker disponível.

## Limitações acompanhadas

| Limitação | Impacto e acompanhamento |
| --- | --- |
| Alerta do parser Jackson YAML 2 | Análise de uso e referências registradas no ADR 0004; reavaliar ao atualizar dependências ou introduzir YAML externo |
| Sem limite de taxa no login | Não há resposta 429 por política de tentativas repetidas; definir proteção na aplicação ou no gateway |
| Sem refresh token ou logout | Tokens expiram no prazo configurado; desativação e mudança de perfil são reavaliadas a cada requisição |
| Sem coletor/alertas externos configurados no projeto | Contadores reiniciam com o processo; consulta manual não substitui monitoramento contínuo |
| H2 na suíte local padrão | Não valida SQL PostgreSQL; usar banco real para a verificação completa |
| Campos duplicados nas respostas | Compatibilidade preservada; retirada somente com evolução principal planejada |
| Corpo HTTP armazenado temporariamente até o limite | Consumo de memória cresce com o limite configurado e com requisições simultâneas |

## Prova de uma regra de negócio

`ApiContractIntegrationTest#reviewOfPendingRequestReturns409` protege a avaliação
somente após conclusão. A prova histórica de mutação removeu essa verificação
numa cópia temporária e observou o teste falhar, recebendo 201 em vez de 409.
O [roteiro de demonstração](demonstracao.md) descreve uma repetição segura da prova.
