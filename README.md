# ServiceHub API

API para publicação, contratação e avaliação de serviços. Clientes contratam;
prestadores publicam e executam serviços; administradores gerenciam os recursos
autorizados. REST e GraphQL compartilham as mesmas regras de negócio.

O projeto nasceu de um PBL acadêmico. Esta documentação descreve seu funcionamento,
suas decisões técnicas e suas evidências de validação.

## Acesso público

| Recurso | Endereço |
| --- | --- |
| API | https://servicehub-api-c7gt.onrender.com |
| Swagger | https://servicehub-api-c7gt.onrender.com/docs |
| OpenAPI v1 | https://servicehub-api-c7gt.onrender.com/api-docs/v1 |
| Saúde | https://servicehub-api-c7gt.onrender.com/actuator/health |
| Versão publicada | https://servicehub-api-c7gt.onrender.com/api/v1/info |

Em 30/11/2026, a publicação respondeu com saúde `UP` e versão `1.2.0`.
Esta revisão contém a correção `1.2.3`. Sua publicação no Render exige aprovação
do CI e promoção da imagem validada. A raiz `/` é protegida e pode responder `401`;
use `/docs` para explorar a API.

## Funcionalidades e tecnologias

- Cadastro e login com JWT, perfis CLIENT, PROVIDER e ADMIN e senhas BCrypt.
- Catálogo de serviços com 21 categorias e autoria vinculada ao prestador autenticado.
- Ordens com preço histórico, agendamento e transições de estado protegidas por bloqueio no banco.
- Avaliação única por ordem concluída, com consulta pública.
- Exclusão lógica de contas e serviços; ordens ativas impedem a desativação.
- Registro de pagamentos como extensão do domínio, sem integração com cobrança externa.
- Erros RFC 9457, correlação por `X-Request-Id`, saúde e métricas restritas.

Java 21, Spring Boot 4.1.2, Spring Security, Spring Data JPA, PostgreSQL, Flyway,
Spring GraphQL, OpenAPI, Actuator e Micrometer. Docker Compose e CI usam
PostgreSQL 16. H2 é uma alternativa apenas para parte dos testes locais.

## Início rápido com Docker

Requer Git e Docker com containers Linux. O build inclui Java e Maven.
Em um clone novo, execute no PowerShell:

```powershell
git clone --branch master https://github.com/CptAndre/ServiceHub-Api.git servicehub-api
cd servicehub-api
```

O Compose tem valores padrão exclusivos para execução local de demonstração e
aceita substituições opcionais por `.env` ou variáveis de ambiente. Não use os
valores padrão em uma publicação. Para testar o contrato da bancada, não é
necessário criar `.env`. Suba a API e o banco:

```powershell
docker compose up -d --build
docker compose ps
curl.exe http://localhost:8090/api/v1/info
curl.exe http://localhost:8090/actuator/health
```

Abra http://localhost:8090/docs. API e banco devem aparecer saudáveis.
A porta externa padrão é 8090; a interna do container é 8080. Se a porta do banco
estiver ocupada, altere `POSTGRES_PORT` no `.env`; a conexão interna continua em 5432.

O Compose mantém os dados em `pg_data16`. Para encerrar preservando o banco:

```powershell
docker compose down
```

Dados antigos do PostgreSQL 15 exigem [exportação e restauração](docs/migracao-postgresql16.md).
Um clone novo cria seu próprio banco; dados e credenciais não são transferidos pelo Git.

## Execução com Java

Requer Java 21 e PostgreSQL. Configure um banco gerenciado pelo Flyway:

```powershell
$env:DB_URL = "jdbc:postgresql://localhost:5432/servicehub"
$env:DB_USERNAME = "postgres"
$env:DB_PASSWORD = "<senha-local>"
$env:JWT_SECRET = "<chave-aleatoria-Base64-com-pelo-menos-32-bytes>"
.\mvnw.cmd spring-boot:run
```

O Flyway aplica as migrações e o Hibernate valida o schema. Não execute o SQL
de referência sobre o banco da aplicação. Consulte [configuração](docs/configuracao.md)
para variáveis, perfil de produção e criação do primeiro administrador.

## Testes

```powershell
.\mvnw.cmd test
```

Sem PostgreSQL configurado, parte da suíte usa H2 e os testes exclusivos de
PostgreSQL são ignorados. Para a validação completa com Docker:

```powershell
$env:SERVICEHUB_TESTCONTAINERS = "true"
$env:SERVICEHUB_REQUIRE_POSTGRES = "true"
.\mvnw.cmd clean verify
```

Também é possível usar um PostgreSQL local exclusivo de teste, conforme o
[guia de validação](docs/validacao.md). Nunca use um banco com dados reais nesses testes.

Com a API local em execução e Python 3 disponível, valide a jornada de contratação:

```powershell
python scripts/smoke_test.py --base-url http://localhost:8090 --expected-version 1.2.3 --write --cors-origin http://localhost:5173 --report target/smoke-test.json
```

`--write` cria registros fictícios e exige um banco de demonstração. Sem essa
opção, o script verifica conexão, saúde e documentação sem cadastrar dados.

## Documentação

- [Configuração e ambientes](docs/configuracao.md).
- [Contrato REST, autenticação e GraphQL](docs/api.md).
- [Arquitetura e modelo de dados](docs/arquitetura.md).
- [Deploy, observabilidade e operação](docs/operacao.md).
- [Validação e limitações conhecidas](docs/validacao.md).
- [Roteiro de demonstração](docs/demonstracao.md).
- [Histórico de versões](CHANGELOG.md).
- [Decisões de arquitetura](docs/adr/0001-ci-deploy-versionamento.md) e [evidências de validação](docs/evidencias/README.md).

O contrato ativo é `/api/v1`; os aliases `/api/...` estão depreciados, sem data
de retirada. A política de compatibilidade está no [contrato da API](docs/api.md).
