# Evidências de validação

## Validação anterior ao commit de entrega

[Validação local de 30/11/2026](2026-11-30-validacao-local.json): versão 1.2.1,
109 testes sem falhas, erros ou ignorados, e jornada de 15 passos no JAR `prod`
com PostgreSQL 18.6 temporário. O relatório registra o SHA-256 do artefato.
Na execução registrada, eram alterações locais sobre `f24e403`, antes do commit
de entrega, sem execução Docker ou deploy. O relatório preserva esse contexto.

## Histórico

Os arquivos em `historico` preservam os relatórios originais da etapa anterior
do PBL. Datas, hashes, nomes de testes, origem e resultados não foram reescritos.
Os nomes externos dos arquivos foram ajustados para organizar o acervo por data.

- [Validação local de 14/11/2026](historico/2026-11-14-validacao-local.json): jornada
  da versão 1.2.0 em JAR `prod` com PostgreSQL 18.6 temporário.
- [Prova de mutação de 14/11/2026](historico/2026-11-14-mutacao-avaliacao.json): falha
  esperada ao retirar a condição de avaliação somente após conclusão.

O nome de teste registrado na prova é o nome usado naquela execução. O teste
atual se chama `ApiContractIntegrationTest#reviewOfPendingRequestReturns409`.
Esses arquivos não demonstram execução da revisão 1.2.1 ou posterior, nem do
deploy atual.

## Novas execuções

Novas execuções geram `target/smoke-test.json` e relatórios JUnit em
`target/surefire-reports`. O relatório atual usa a origem `ServiceHub API smoke test`
e não inclui o antigo campo de classificação acadêmica `official_bench`.
O CI guarda as novas evidências como artifacts identificados pelo SHA do commit.
O [guia de validação](../validacao.md) distingue cada ambiente e revisão.
