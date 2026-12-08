# Deploy, observabilidade e operação

## Publicação e rastreabilidade

A API pública está em https://servicehub-api-c7gt.onrender.com.
A verificação de 30/11/2026 encontrou versão `1.2.0` e saúde `UP`.
A revisão `1.2.3` deve ser promovida para o serviço hospedado somente após
aprovação do CI e validação da imagem correspondente.

O workflow `.github/workflows/ci.yml` executa em pushes e pull requests para
`master` e `main`:

1. Executa `mvnw verify` com PostgreSQL 16 real e salva o JAR aprovado.
2. Empacota esse JAR no estágio `prebuilt`, sem recompilar, e inicia o Compose.
3. Aguarda a saúde da API e do banco e executa o smoke test na imagem em execução.
4. Em push, publica a mesma imagem no GHCR, identificada pelo SHA do commit.

Pull requests não publicam imagens. Os relatórios de testes e de smoke ficam nos
artifacts do workflow. O resumo da publicação apresenta a referência e o digest
da imagem testada.

## Configuração no Render

Use `SPRING_PROFILES_ACTIVE=prod`, `SERVER_PORT=10000`, chave JWT própria,
credenciais do banco e origens CORS explícitas, conforme o
[guia de configuração](configuracao.md). O health check é `/actuator/health`.

`DB_URL` usa o formato JDBC:

```text
jdbc:postgresql://<hostname-interno>:5432/<nome-do-banco>
```

Hostname e nome vêm dos dados de conexão interna do PostgreSQL gerenciado.
O `?` não faz parte do nome do banco; ele separa parâmetros opcionais da URL.
Usuário e senha ficam em `DB_USER` e `DB_PASS`, fora da URL e do repositório.

`deploy/render.yaml.example` é um modelo de configuração. Seus nomes, plano,
região e referência de imagem não comprovam a configuração do serviço existente.
O modelo não é aplicado automaticamente nem substitui as variáveis já configuradas.

Para atualizar a publicação:

1. Revise as alterações, execute a validação local e registre o commit quando autorizado.
2. Aguarde todos os jobs do CI desse SHA terminarem com sucesso.
3. Selecione no Render a imagem aprovada, preferindo a referência por digest.
   Não use `latest` nem reconstrua outro artefato por ambiente.
4. Após o deploy, confira saúde, versão, Swagger e o fluxo da aplicação.
5. Ao atualizar da versão 1.2.0 para 1.2.1 ou posterior, faça login novamente:
   os tokens antigos identificavam o e-mail e deixam de ser aceitos.

## Verificação externa

Execute no seu computador; não é necessário um terminal dentro do Render:

```powershell
curl.exe https://servicehub-api-c7gt.onrender.com/actuator/health
curl.exe https://servicehub-api-c7gt.onrender.com/api/v1/info
python scripts/smoke_test.py --base-url https://servicehub-api-c7gt.onrender.com --report target/smoke-publico.json
```

O comando sem `--write` não cadastra dados. Para conferir uma versão específica,
acrescente `--expected-version` com o valor da imagem promovida. A jornada com
`--write` cria contas e ordens fictícias; reserve-a ao banco de demonstração.

Um `401` na raiz `/` é esperado. A interface de exploração está em `/docs`.
No Swagger, use o cadastro para obter o ID, faça login e informe o token em
**Authorize** nas operações protegidas.

## Saúde e métricas

| Endpoint | Acesso | Conteúdo |
| --- | --- | --- |
| `/api/v1/info` | Público | Status e versão do artefato |
| `/actuator/info` | Público | Nome e versão da aplicação |
| `/actuator/health` | Público | Saúde resumida, sem detalhes do banco |
| `/actuator/health/readiness` | Público | Prontidão incluindo banco |
| `/actuator/metrics` | ADMIN | Métricas do processo |
| `/actuator/prometheus` | ADMIN | Séries no formato Prometheus |

Detalhes da saúde exigem ADMIN. Métricas respondem `401` sem token e `403` para
CLIENT ou PROVIDER. `env`, `configprops` e `heapdump` não são expostos na web.

O contador `servicehub.service_requests.transitions` aparece como
`servicehub_service_requests_transitions_total` no Prometheus. Sua única tag é
`to`, com os cinco estados da ordem. A criação conta como `PENDING`; mudanças
contam somente depois do commit. Falhas e rollbacks não incrementam o contador.

```promql
sum by (to) (rate(servicehub_service_requests_transitions_total[5m]))
```

O contador mede eventos, não o estoque de ordens. Reinicia com o processo e não
substitui um histórico de auditoria. A configuração de coletor e alertas externos
é uma etapa de operação separada.

## Correlação e logs

`X-Request-Id` é devolvido nas respostas processadas pelos filtros da aplicação.
IDs recebidos devem ter de 1 a 64 letras ASCII, números, pontos, sublinhados ou
hífens; outros valores são substituídos por UUID. O mesmo identificador acompanha
REST, GraphQL e o MDC, que é limpo ao final.

```powershell
curl.exe -i -H "X-Request-Id: demonstracao-servicehub" http://localhost:8090/api/v1/info
docker compose logs --tail 150 api postgres
```

Em desenvolvimento os logs são texto; em `prod`, JSON ECS. Falhas inesperadas
registram o tipo da exceção e o identificador, sem mensagem interna com dados
pessoais. Para investigar SQL localmente, use `org.hibernate.SQL` sem habilitar
logs de parâmetros ou `spring.jpa.show-sql`.

## Dados e fechamento de versão

Preserve os volumes e faça backup antes de migrar dados. O
[guia PostgreSQL 15→16](migracao-postgresql16.md) descreve a exportação/restauração.
A V10 renomeia tabelas antigas: uma aplicação anterior a essa migração não pode
coexistir com a atual por uma troca simples de instâncias.

A tag `etapa-final` deve apontar para o commit revisado, aprovado pelo CI e
correspondente à imagem publicada. Não crie a tag enquanto houver alterações
locais pendentes da entrega. O estado dos testes de um SHA anterior não comprova
os arquivos que ainda não foram commitados.
