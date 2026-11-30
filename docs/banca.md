# Roteiro local da banca

Este roteiro usa somente o material distribuído: Aula 16 e código do projeto.
O Mapa de Construção e o frontend oficial não foram fornecidos. O relatório
gerado aqui não é o relatório oficial do professor.

## Preparação

Em uma máquina com Docker, configure `.env` a partir do exemplo. Para dados já
existentes no PostgreSQL 15, consulte antes [o guia de migração](migracao-postgresql16.md).

```powershell
docker compose up -d --build --wait
docker compose ps
curl.exe http://localhost:8090/api/v1/info
curl.exe http://localhost:8090/actuator/health
$env:SERVICEHUB_TESTCONTAINERS = "true"
$env:SERVICEHUB_REQUIRE_POSTGRES = "true"
.\mvnw.cmd verify
python scripts/smoke_test.py --base-url http://localhost:8090 --expected-version 1.2.0 --write --cors-origin http://localhost:5173 --report target/checkpoint-local.json
```

O último comando cria contas e ordens fictícias; não o execute num banco com dados
reais de usuários. O relatório não guarda senhas, tokens ou corpos das respostas.
Uma execução sem `--write` verifica conexão, saúde, documentação e CORS.
Sem Docker, também é possível usar um PostgreSQL local exclusivo de teste com as
variáveis `SERVICEHUB_TEST_DB_*` documentadas no README.

## Cinco movimentos

1. **Problema:** contratação entre cliente e prestador, preço histórico e avaliação
   após conclusão. Mostre os papéis e a jornada.
2. **Arquitetura:** apresente [contexto e containers](arquitetura.md), camadas,
   banco, migrations e autorização. Explique que GraphQL compartilha os services.
3. **Demonstração:** execute os 15 passos do roteiro local. Abra `/docs` para
   conferir entradas, respostas e JWT. Identifique claramente a origem do roteiro.
4. **Decisões:** escolha três ADRs e explique contexto, alternativas, custo e
   evidência: PostgreSQL real nos testes, bloqueio de ordens, contrato de erro ou
   métricas após commit. Não é necessário ler os cinco ADRs inteiros.
5. **Prova:** mostre a regra em `AvaliacaoService.salvar` e o teste abaixo. Remover
   a verificação de `COMPLETED` faz uma avaliação pendente responder 201 em vez de
   409 e deve deixar o teste vermelho. Restaure a regra e rode novamente.

```powershell
.\mvnw.cmd test "-Dtest=Aula16CheckpointIntegrationTest#reviewOfPendingRequestReturns409"
```

Configure PostgreSQL real antes da prova. Ensaie a alteração numa cópia separada;
não entregue nem faça commit com a regra removida. A alteração não exige mudar
uma migration nem a asserção do teste.

## Persistência e plano B

Depois de criar os registros fictícios, use `docker compose down` e
`docker compose up -d --wait`, sem remover volumes. No Swagger, faça login com
uma conta própria e confirme que uma ordem continua disponível. O roteiro não
expõe suas credenciais no relatório; mantenha uma conta de demonstração separada
se precisar repetir essa consulta manual.

Se houver falha, leia o ProblemDetail, copie `X-Request-Id` e procure o mesmo id
nos logs. Guarde o relatório local da véspera e os relatórios JUnit. O pipeline
também publica o relatório do roteiro como artifact. Um vídeo pode complementar
a evidência, mas não foi produzido nesta tarefa.

## Fechamento

Confira README, `.env.example`, diagnóstico, ADRs, acesso do professor ao
repositório e CI verde do commit exato. Só depois do commit final revisado crie
`git tag -a etapa-final -m "versão da banca"` e publique a tag quando for entregar.
Não marque o commit anterior como se já contivesse estas mudanças.

Data, duração, composição e ordem da banca dependem do AVA e não foram inferidas.
