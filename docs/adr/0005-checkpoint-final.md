# ADR 0005: Contrato e evidências locais para a Aula 16

Data: 14 de novembro de 2026.
Status: aceito e implementado localmente.

## Contexto

A Aula 16 explicita ProblemDetail, identidade do prestador obtida do token,
campos `providerId` e `totalPrice`, avaliações públicas, porta 8090 e CORS para
localhost:5173. O Mapa de Construção e o frontend de referência não foram
distribuídos ao aluno. Não é possível afirmar conformidade com seus detalhes,
tipos de erro, caminhos não apresentados ou numeração RN01–RN13.

## Alternativas e decisão

Consideramos aguardar os materiais ou implementar os requisitos conhecidos com
evidência própria. Adotamos a segunda opção para preparar a entrega local.
O script existente passa a executar os 15 passos descritos nos slides, usando
as rotas documentadas deste projeto, e emite um relatório identificado como local.
Não construímos uma cópia presumida do frontend oficial.

Erros MVC e dos filtros de autenticação, autorização e tamanho de corpo usam
`ProblemDetail` com `application/problem+json`. A implementação continua baseada
em `ResponseEntityExceptionHandler`, preservando os status e headers do Spring,
incluindo `Allow` e `Retry-After`. O corpo acrescenta `type`, `title`, `detail`
e `instance`; `timestamp`, `erro` e `mensagens` permanecem como extensões de
compatibilidade. Falhas 5xx continuam sem detalhes internos.

Sem os identificadores do Mapa, definimos o tipo local estável
`urn:servicehub:problem:http-<status>`. Ele não representa um identificador
fornecido pelo professor. O id de correlação é incluído quando disponível;
`instance` contém somente o caminho, sem query string.

Respostas acrescentam nomes em inglês e conservam os nomes portugueses já
consumidos. Rejeitamos renomear todos os campos de uma vez, pois quebraria
clientes sem necessidade. A versão do artefato passa para 1.2.0; a URL segue v1.
Os caminhos REST existentes também são preservados, pois não conhecemos os do Mapa.

A publicação é exclusiva de PROVIDER e usa o usuário autenticado. O DTO REST
não possui `providerId`/`prestadorId`; valores antigos enviados são ignorados.
ADMIN continua administrando e desativando recursos, mas não publica um serviço
em nome de outro usuário nessa operação. No GraphQL, o campo antigo é opcional,
depreciado e ignorado. Removê-lo imediatamente quebraria queries existentes.

GET das avaliações é público; cadastrar avaliações ainda exige autorização e
as regras de autoria, conclusão e unicidade. A documentação em `/docs` mostra
esse acesso e o formato de erro efetivo.

O Compose usa PostgreSQL 16 e o novo volume `pg_data16`. A alternativa de trocar
somente a imagem reutilizaria arquivos incompatíveis do PostgreSQL 15. O volume
antigo `pg_data` permanece recuperável pelo override `docker-compose.postgres15.yml`;
dados existentes exigem exportação/restauração documentada.

## Consequências e limites

Há campos de resposta duplicados durante a compatibilidade. A representação
de erro e a permissão de publicar como ADMIN mudam para corrigir o contrato do
semestre; consumidores devem aceitar o novo media type. Não houve alteração das
migrações do professor.

Os testes de contrato verificam identidade, fluxo, avaliações públicas, CORS,
OpenAPI e ProblemDetail nos filtros e no MVC. Uma prova isolada de mutação remove
a regra de avaliação somente numa cópia temporária e exige falha do teste.
O código de trabalho permanece com a regra habilitada.

O relatório local, a prova e os testes são evidências próprias. A seção 12,
o frontend oficial e os tipos exigidos por ele continuam não verificáveis sem
distribuição. Render e hospedagem pública ficam fora desta etapa. A tag final
deve apontar para o commit revisado, após o CI passar.

## Referências

- Aula 16, slides 13–19, 21–27 e 31–34, material local do professor.
- [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457.html).
- [ProblemDetail no Spring MVC](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-ann-rest-exceptions.html).
- [Imagem oficial PostgreSQL e upgrades](https://hub.docker.com/_/postgres).
