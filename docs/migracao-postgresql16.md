# Dados existentes do PostgreSQL 15

O Compose atual usa PostgreSQL 16 com `pg_data16`. O antigo `pg_data` não é
apagado nem montado no servidor 16. Um clone novo começa com um banco vazio.
Se você precisa dos dados antigos, faça a migração abaixo antes de iniciar a API
no banco novo. Docker precisa estar disponível; esta sequência não é executada
automaticamente pela aplicação.

Execute na mesma pasta e com o mesmo nome de projeto Compose usado anteriormente,
mantendo as credenciais antigas no `.env`. Guarde uma cópia segura do backup.

1. Pare a API, suba o servidor 15 com seu volume original e exporte em formato custom:

```powershell
docker compose stop api
docker compose -f docker-compose.yml -f docker-compose.postgres15.yml up -d --wait postgres
New-Item -ItemType Directory -Force backup
docker compose -f docker-compose.yml -f docker-compose.postgres15.yml exec -T postgres sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc -f /tmp/servicehub15.dump'
docker compose -f docker-compose.yml -f docker-compose.postgres15.yml exec -T postgres pg_restore --list /tmp/servicehub15.dump
docker compose -f docker-compose.yml -f docker-compose.postgres15.yml cp postgres:/tmp/servicehub15.dump backup/servicehub15.dump
```

2. Somente após conferir o sucesso da exportação e a cópia local, pare o servidor
15 e suba o 16. O destino deve estar vazio, sem a API ter criado tabelas:

```powershell
docker compose -f docker-compose.yml -f docker-compose.postgres15.yml stop postgres
docker compose up -d --wait postgres
docker compose cp backup/servicehub15.dump postgres:/tmp/servicehub15.dump
docker compose exec -T postgres sh -c 'pg_restore -U "$POSTGRES_USER" -d "$POSTGRES_DB" --no-owner --no-acl --single-transaction /tmp/servicehub15.dump'
```

3. Confira que a restauração terminou sem erro e inicie a aplicação:

```powershell
docker compose up -d --build --wait api
curl.exe http://localhost:8090/actuator/health
```

Se uma etapa falhar, pare nela e preserve o backup e os dois volumes. Não use
`down -v`, não apague tabelas para forçar a importação e não reutilize os arquivos
do servidor 15 no 16. O histórico Flyway faz parte do dump e deve acompanhar os
dados. Valide cadastros, ordens e avaliações antes de descontinuar o ambiente antigo.

Para somente consultar o ambiente anterior, o override continua disponível;
isso troca o servidor selecionado pelo Compose e exige a API parada. Nenhum
comando deste guia apaga o volume antigo.
