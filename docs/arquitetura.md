# Arquitetura para a apresentação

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
O roteiro Python é uma ferramenta local, não um serviço de produção. Não há
coletor externo ou hospedagem pública ativados nesta etapa.

No C4, container significa uma unidade executável ou de armazenamento; não é
sinônimo de Docker. Aqui a aplicação e o PostgreSQL também rodam em Docker.

## Responsabilidades dentro da API

`controller` e GraphQL recebem e validam entradas; `service` aplica as regras,
autorizações de propriedade e transações; `repository` acessa os dados via JPA.
DTOs controlam o que entra e sai. Os dois protocolos compartilham os services.

Os filtros tratam JWT, CORS, limite de corpo e correlação. O handler transforma
exceções HTTP em ProblemDetail sem mudar o status escolhido pelo framework.
Flyway cria o schema; Hibernate usa `ddl-auto=validate` nos ambientes reais.

O banco central possui `users`, `services`, `service_requests` e `reviews`.
`pagamentos` é uma extensão local e `legacy_*` preserva dados anteriores.
Uma ordem guarda seu preço histórico. Atualizações de estado usam bloqueio de
linha; a métrica só aumenta depois do commit.
