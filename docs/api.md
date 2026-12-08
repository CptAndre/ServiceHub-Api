# Contrato da API

O contrato REST ativo usa `/api/v1`. O documento OpenAPI está em `/api-docs/v1`
e o Swagger em `/docs`. Operações de negócio exigem `Authorization: Bearer <accessToken>`,
exceto cadastro, login, informações e consulta pública de avaliações.

## Cadastro e autenticação

`POST /api/v1/auth/register` aceita CLIENT e PROVIDER; ADMIN não pode ser criado
pelo cadastro público:

```json
{
  "fullName": "Ana Silva",
  "email": "ana@example.com",
  "phone": "11999999999",
  "password": "<senha-propria-de-pelo-menos-8-caracteres>",
  "role": "CLIENT"
}
```

O cadastro devolve o ID e o perfil criado em `role` e `papel` (por exemplo,
`"PROVIDER"`). Guarde o ID para contratar um serviço.
`POST /api/v1/auth/login` recebe `email` (ou `username`) e `password`, e devolve
`accessToken`, `tokenType`, `expiresIn` e `roles`.

O JWT identifica o ID permanente da conta. Trocar o e-mail não transfere um token
para outra conta que venha a reutilizá-lo. A cada requisição, a API consulta o
usuário e exige conta ativa e perfil igual ao registrado no token.
Na atualização de 1.2.0 para 1.2.1, tokens antigos cujo sujeito era o e-mail são
recusados: faça login novamente. Não há refresh token ou endpoint de logout.

## Serviços e ordens

Publique como PROVIDER em `POST /api/v1/services` (a rota em português
`POST /api/v1/servicos` também é aceita):

```json
{
  "title": "Suporte técnico",
  "description": "Atendimento residencial",
  "price": 150.00,
  "category": "SUPORTE_TECNICO"
}
```

O prestador vem da identidade autenticada. `providerId` e `prestadorId` enviados
por clientes antigos são ignorados. ADMIN não publica em nome de um prestador
nessa operação. Existem 21 categorias no enum `ServiceCategory` e no OpenAPI.

Contrate como CLIENT em `POST /api/v1/service-requests`:

```json
{
  "serviceId": 2,
  "scheduledAt": "2030-05-10T09:00:00",
  "notes": "Apartamento 302"
}
```

O cliente é identificado pelo token; o ID não é aceito no corpo dessa rota. Também
é mantida a rota `POST /api/v1/contratos/bookings` para clientes existentes. O preço
é copiado do serviço e não muda se o catálogo for atualizado.

O prestador responsável ou ADMIN altera o estado em
`PATCH /api/v1/service-requests/{id}/status`, com corpo como
`{"status":"ACCEPTED"}`. A rota antiga `PATCH /api/v1/contratos/{id}` permanece
disponível. O fluxo é
`PENDING` → `ACCEPTED` → `IN_PROGRESS` → `COMPLETED`.
Uma ordem não finalizada também pode ir para `CANCELLED`. Estados finais não
podem ser reabertos. Alterações concorrentes da mesma ordem são serializadas.

## Avaliações e desativação

`POST /api/v1/service-requests/{id}/reviews` recebe `rating` e `comment`.
`POST /api/v1/avaliacoes` continua disponível com `rating`, `comment` e `requestId`.
Somente o cliente da ordem, ou ADMIN em seu nome, pode avaliar uma ordem concluída,
uma única vez. `GET /api/v1/services/{id}/reviews` e
`GET /api/v1/prestadores/{id}/avaliacoes` são públicos.

Exclusões de usuários e serviços são lógicas. Ordens ativas impedem a desativação.
Usuários inativos não fazem login e seus tokens deixam de ser aceitos.

## Erros e limites

O MVC e os filtros de segurança e tamanho do corpo respondem com RFC 9457 e
`application/problem+json`: `type`, `title`, `status`, `detail` e `instance`.
Os tipos de autenticação e autorização são `urn:servicehub:problem:unauthorized` e
`urn:servicehub:problem:forbidden`; transições inválidas usam
`urn:servicehub:problem:invalid-transition`. Os demais tipos são
`urn:servicehub:problem:http-<status>`. `instance` contém o caminho,
sem query string. `timestamp`, `erro` e `mensagens` são extensões de compatibilidade;
`requestId` correlaciona a resposta com o log quando disponível.

O handler conserva os status e headers do Spring, incluindo `Allow` e `Retry-After`.
Falhas 5xx não expõem detalhes internos. O limite padrão do corpo é 1 MiB,
incluindo requisições chunked, com resposta `413` quando excedido.

## Compatibilidade e depreciação

Entradas portuguesas continuam aceitas onde há aliases, como `titulo`, `descricao`,
`preco`, `categoria`, `nota`, `comentario` e `contratoId`. As respostas preservam
nomes anteriores e acrescentam nomes em inglês. CPF e documento pertencem somente
ao histórico do banco e não fazem parte do contrato atual.

As rotas em inglês documentadas acima atendem à bancada e fazem parte do contrato
ativo. As rotas em português dentro de `/api/v1` continuam disponíveis para os
clientes já existentes. Os aliases **sem versão** `/api/...` encaminham às mesmas
operações e estão depreciados. Não existe v2 ou retirada agendada.

| Header dos aliases antigos | Significado |
| --- | --- |
| `Deprecation` | `LEGACY_API_DEPRECATION_DATE`, em segundos Unix precedidos por `@` |
| `Sunset` | Data HTTP de retirada, somente com `LEGACY_API_SUNSET_DATE` definida |
| `Link` | `/api-docs/v1` com `rel="describedby"` |

Uma remoção exige anúncio no changelog, guia de migração e pelo menos 90 dias de
convivência. O código rejeita `Sunset` inferior a esse prazo após a depreciação.
A configuração não desliga endpoints automaticamente; a retirada deve ser
implementada explicitamente. Mudanças incompatíveis exigem nova versão principal.

Os textos são armazenados sem codificação HTML. Interfaces devem renderizá-los
como texto ou aplicar codificação adequada ao contexto de exibição.

## GraphQL

`POST /graphql` compartilha os services, as transações e as regras de autorização
do REST. As consultas são `provider`, `providers` e `servicesByProvider`; as
mutations são `createService` e `bookService`.

`createService` exige `category` e usa o prestador autenticado. O antigo input
`providerId` é opcional, depreciado e ignorado. `bookService` recebe `clientId`
e `serviceId`, com a mesma verificação de autoria do REST. O schema está em
`src/main/resources/graphql/servicehub.graphqls`.

O GraphiQL fica em `/graphiql` no desenvolvimento e é desligado no perfil `prod`.
