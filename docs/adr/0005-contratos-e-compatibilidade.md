# ADR 0005: Contratos HTTP e compatibilidade

Data: 14 de novembro de 2026. Revisão documental: 30 de novembro de 2026.
Status: aceito e implementado.

## Contexto

A API precisava unificar erros HTTP, obter a autoria do serviço pela identidade
autenticada e oferecer nomes de campos em inglês sem interromper consumidores
que já usavam as representações portuguesas.

## Decisão

MVC e filtros de autenticação, autorização e tamanho do corpo usam RFC 9457,
com `application/problem+json`. O handler estende `ResponseEntityExceptionHandler`
e preserva os status e headers escolhidos pelo Spring, como `Allow` e `Retry-After`.
Falhas 5xx não expõem detalhes internos.

O tipo estável é `urn:servicehub:problem:http-<status>`. `timestamp`, `erro` e
`mensagens` permanecem como extensões compatíveis. `requestId` é incluído quando
disponível, e `instance` contém somente o caminho, sem query string.

Respostas acrescentam nomes em inglês e conservam os nomes portugueses.
Renomear todos os campos de uma vez quebraria clientes existentes. A versão do
artefato passou a 1.2.0; a URL do contrato continua v1.

A publicação de serviço exige PROVIDER e obtém o prestador autenticado. O DTO
REST não possui campo de propriedade. No GraphQL, o antigo `providerId` é
opcional, depreciado e ignorado. ADMIN administra os recursos autorizados, mas
não publica um serviço em nome de outro prestador nessa operação.

A consulta de avaliações é pública. A criação exige autorização e regras de
autoria, conclusão e unicidade, documentadas no OpenAPI.

O Compose usa PostgreSQL 16 e `pg_data16`. Trocar somente a imagem reutilizaria
arquivos incompatíveis do PostgreSQL 15. O volume anterior `pg_data` permanece
recuperável pelo override; dados existentes exigem exportação/restauração.

## Consequências e evidências

Alguns campos aparecem duas vezes nas respostas durante a compatibilidade.
Consumidores precisam aceitar `application/problem+json`. Rotas REST, migrações
aplicadas e schema de referência foram preservados.

`ApiContractIntegrationTest` verifica autoria, jornada, avaliações públicas, CORS,
OpenAPI e erros no MVC e filtros. O smoke test exercita a imagem em execução.
Uma prova histórica de mutação comprovou que remover a regra de conclusão
deixa o teste de avaliação vermelho, sem alterar o código entregue.

Os relatórios históricos mantêm seus metadados originais; a atualização de nomes
de testes e documentos não altera o que foi executado anteriormente.

## Referências

- [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457.html).
- [ProblemDetail no Spring MVC](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-ann-rest-exceptions.html).
- [Imagem PostgreSQL e upgrades](https://hub.docker.com/_/postgres).
