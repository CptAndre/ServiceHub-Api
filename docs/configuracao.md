# Configuração e ambientes

## Variáveis

| Variável | Uso |
| --- | --- |
| `DB_URL` | URL JDBC, por exemplo `jdbc:postgresql://localhost:5432/servicehub` |
| `DB_USER` / `DB_USERNAME` | Usuário; `DB_USER` tem precedência |
| `DB_PASS` / `DB_PASSWORD` | Senha; `DB_PASS` tem precedência |
| `JWT_SECRET` | Chave Base64 com pelo menos 32 bytes aleatórios |
| `JWT_EXPIRATION_MS` | Validade do token em milissegundos; padrão 86400000 |
| `SERVER_PORT` / `PORT` | Porta da aplicação; `SERVER_PORT` tem precedência |
| `CORS_ALLOWED_ORIGINS` | Origens permitidas, separadas por vírgula; sem `*` |
| `MAX_PAYLOAD_SIZE_BYTES` | Limite real do corpo HTTP; padrão 1048576 bytes |
| `MAX_REQUEST_SIZE` / `MAX_FILE_SIZE` | Limites adicionais do servidor e de multipart |
| `SERVICEHUB_ADMIN_EMAIL` / `SERVICEHUB_ADMIN_PASSWORD` | Bootstrap opcional do primeiro ADMIN |
| `SPRING_PROFILES_ACTIVE` | `prod` ativa as exigências de produção |

`APP_CORS_ALLOWED_ORIGINS` continua como alias de `CORS_ALLOWED_ORIGINS`.
O limite de corpo aceita valores positivos menores que 2147483647 bytes; valores
grandes aumentam a memória necessária por requisição. O padrão é 1 MiB.

## Desenvolvimento

O perfil padrão importa `.env` opcionalmente. `.env.example` contém somente
valores de demonstração. A chave JWT de desenvolvimento é pública e deve ser
substituída em qualquer ambiente compartilhado.

A porta padrão é 8090. No Compose, `API_PORT` escolhe a porta externa e a API
escuta internamente em 8080. `DB_NAME`, `POSTGRES_PORT`, `DB_USERNAME` e
`DB_PASSWORD` configuram o banco local. O banco usa o volume `pg_data16`.

## Produção

`SPRING_PROFILES_ACTIVE=prod` exige URL JDBC, usuário, senha e chave JWT próprios.
O perfil não importa `.env`, rejeita a chave de demonstração e exige uma lista
explícita de origens CORS. Use as origens dos consumidores que acessarão a API
pelo navegador, incluindo esquema e porta quando aplicável.

O GraphiQL é desligado em produção; `POST /graphql` permanece disponível.
Os logs usam JSON ECS. Corpos, tokens, senhas e parâmetros SQL não são registrados
pelos logs da aplicação. As configurações de produção preservam a privacidade
dos detalhes JDBC.

## Primeiro administrador

Defina as duas variáveis `SERVICEHUB_ADMIN_*` para criar uma conta ADMIN na
inicialização. Use senha própria com pelo menos 12 caracteres e até 72 bytes UTF-8.
O bootstrap não altera a senha de uma conta existente nem promove outro perfil.
Credenciais reais ficam no ambiente de execução e não devem entrar no Git.

## Evolução do banco

V1–V8 registram a estrutura anterior. V9 cria as quatro tabelas centrais da
referência; V10 transfere os dados e preserva as tabelas anteriores como `legacy_*`.
`pagamentos` permanece como extensão e passa a referenciar `service_requests`.

Clientes, contratos e avaliações mantêm seus IDs. Prestadores recebem IDs acima
do maior ID de cliente. Serviços anteriores sem categoria entram como `OUTROS`;
contratos avulsos recebem um serviço histórico inativo. Os instantes de criação
dos registros novos correspondem à migração quando não existiam na origem.

As contas migradas ficam inativas, sem senha recuperável. Um ADMIN deve atribuir
e-mail e senha reais e definir `ativo: true` na atualização para habilitá-las.
CPF e documentos continuam somente nas tabelas históricas. Prestadores sem
e-mail anterior recebem um endereço reservado em `servicehub.invalid`.

Duplicidades de e-mail, nomes incompatíveis, preços inválidos, avaliações
repetidas e vínculos inconsistentes interrompem a migração, sem truncar ou
descartar dados. Corrija a origem e tente novamente. Faça backup antes de migrar
um banco com dados importantes.

Migrações aplicadas são imutáveis. Mudanças futuras exigem uma nova migração;
o arquivo SQL de referência serve à comparação automatizada do schema.
