# Arquitetura do ServiceHub

## Contexto

```mermaid
flowchart LR
    C([Cliente]) -->|HTTP JSON e JWT| S[ServiceHub]
    P([Prestador]) -->|HTTP JSON e JWT| S
    A([Administrador]) -->|HTTP JSON e JWT| S
    V([Visitante]) -->|Consulta pública de avaliações e saúde| S
```

As formas arredondadas representam pessoas; o retângulo é o sistema.
O cliente contrata e avalia. O prestador publica e executa serviços.
O administrador opera recursos autorizados e consulta métricas restritas.

## Containers

```mermaid
flowchart LR
    U([Usuários]) -->|HTTP JSON, REST ou GraphQL, JWT| API
    CLI[Swagger, curl ou roteiro Python] -->|HTTP e X-Request-Id| API
    subgraph LOCAL[Ambiente Docker Compose local]
      API[API Java 21 e Spring Boot 4<br/>porta externa 8090, interna 8080]
      DB[(PostgreSQL 16<br/>volume pg_data16)]
      API -->|JDBC; migrações Flyway no início| DB
    end
    ADMIN([Administrador]) -->|JWT; métricas e detalhes de saúde| API
```

Legenda: pessoas usam formas arredondadas; ferramentas e aplicação são retângulos;
o cilindro é o banco; a moldura indica o Compose. Cada seta identifica o tráfego.
O roteiro Python é uma ferramenta de validação, não um serviço de produção.
O Compose usa PostgreSQL 16; a publicação usa um banco gerenciado no Render.

No C4, container significa uma unidade executável ou de armazenamento; não é
sinônimo de Docker. No ambiente local, aplicação e PostgreSQL também rodam em Docker.

## Publicação

```mermaid
flowchart LR
    U([Usuários e ferramentas]) -->|HTTPS e JWT| API[ServiceHub API no Render]
    CI[GitHub Actions] -->|Imagem aprovada por SHA e digest| GHCR[GHCR]
    GHCR -->|Promoção da imagem| API
    API -->|JDBC pela conexão interna| DB[(PostgreSQL gerenciado)]
```

A URL pública é https://servicehub-api-c7gt.onrender.com.
A porta HTTP é configurada pelo ambiente. A produção usa perfil `prod`, segredo
JWT próprio, CORS explícito e logs JSON. A promoção da imagem ocorre após o CI;
as alterações locais não atualizam o serviço automaticamente.

## Responsabilidades dentro da API

`controller` e GraphQL recebem e validam entradas; `service` aplica as regras,
autorizações de propriedade e transações; `repository` acessa os dados via JPA.
DTOs controlam o que entra e sai. Os dois protocolos compartilham os services.

Os filtros tratam JWT, CORS, limite de corpo e correlação. O JWT identifica o ID
permanente da conta; o login continua usando e-mail. O corpo é lido com limite
antes de chegar ao MVC, incluindo requisições sem tamanho declarado. O handler transforma
exceções HTTP em ProblemDetail sem mudar o status escolhido pelo framework.
Flyway cria o schema; Hibernate usa `ddl-auto=validate` nos ambientes reais.

O banco central possui `users`, `services`, `service_requests` e `reviews`.
`pagamentos` é uma extensão local e `legacy_*` preserva dados anteriores.
Uma ordem guarda seu preço histórico. Atualizações de estado usam bloqueio de
linha; a métrica só aumenta depois do commit.

## Decisões registradas

- [ADR 0001: CI, publicação e versionamento](adr/0001-ci-deploy-versionamento.md).
- [ADR 0002: Observabilidade e correlação](adr/0002-observabilidade-e-correlacao.md).
- [ADR 0003: Concorrência das ordens](adr/0003-concorrencia-das-ordens.md).
- [ADR 0004: Dependências e pendência YAML](adr/0004-atualizacoes-de-seguranca.md).
- [ADR 0005: Contratos e compatibilidade](adr/0005-contratos-e-compatibilidade.md).
- [ADR 0006: Identidade JWT e limite do corpo](adr/0006-identidade-jwt-e-limite-http.md).
