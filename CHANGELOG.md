# Changelog

## 1.2.3 — Compatibilidade com a bancada registrada em 2026-12-08

- Rotas do contrato de avaliação adicionadas para publicar serviços, contratar,
  atualizar estados e avaliar ordens usando os caminhos da bancada.
- Consultas públicas de avaliações disponíveis pelo ID do serviço.
- Tipos ProblemDetail identificam `unauthorized`, `forbidden` e
  `invalid-transition`, como exige a bancada.
- Docker Compose inicia em clone limpo com padrões locais de demonstração; `.env`
  continua opcional e pode substituir os valores.
- Teste de contrato cobre o fluxo e os três erros da bancada.

## 1.2.2 — Ajuste de contrato registrado em 2026-12-07

- Cadastro aceita senhas com pelo menos 8 caracteres e até 72 bytes UTF-8,
  compatível com o payload da bancada.
- Resposta do cadastro inclui o perfil criado em `role` e `papel`, validado pela bancada.
- Teste de contrato cobre cadastro e login com a senha usada pela bancada.

## 1.2.1 — Revisão registrada em 2026-11-30

- JWT e principal autenticado vinculados ao ID permanente da conta, impedindo
  transferência de identidade quando um e-mail é alterado e reutilizado.
- Tokens do formato anterior exigem novo login após a atualização.
- Limite de corpo HTTP verificado pelos bytes recebidos, incluindo requisições
  sem `Content-Length`, com resposta `413` e correlação preservadas.
- Variáveis de limite de corpo e multipart encaminhadas ao container pelo Compose.
- Testes de regressão para reutilização de e-mail e requisições HTTP chunked.
- Remoção da dependência Commons Text e da validação de CPF sem uso no contrato atual.
- Metadados Maven preenchidos e comentários próprios revisados.
- Documentação organizada por uso, configuração, arquitetura, operação e validação;
  URL pública registrada e evidências anteriores preservadas como histórico.

A promoção no Render e a tag final exigem aprovação do CI e validação da imagem
correspondente. Não há mudança nas migrações nem no schema de referência.

## 1.2.0 — Implementação registrada em 2026-11-14

- ProblemDetail RFC 9457 no MVC e filtros, preservando status, headers e extensões anteriores.
- Publicação de serviço pelo prestador autenticado; propriedade retirada da entrada REST
  e depreciada no input GraphQL.
- Campos em inglês acrescentados às respostas, aliases de entrada e avaliações públicas.
- Porta externa 8090, Swagger em `/docs` e CORS explícito para desenvolvimento.
- PostgreSQL 16 no Compose, com volume separado e guia de migração dos dados do 15.
- Smoke test de 15 passos com relatório no CI, testes de contrato e prova de mutação.
- Métricas de transições após commit, correlação REST/GraphQL e logs JSON em produção.
- Spring Boot 4.1.2, correções adicionais de dependências e registro do risco YAML no ADR 0004.
- CI testa PostgreSQL e a imagem Docker e publica a imagem aprovada por SHA no GHCR.

A publicação no Render foi verificada em 30/11/2026 com saúde `UP` e versão `1.2.0`.

## 1.1.0 — Implementação registrada em 2026-11-07

- Contrato REST `/api/v1` e documento OpenAPI `/api-docs/v1`.
- Aliases `/api/...` preservados e depreciados, sem remoção agendada.
- Health e readiness com Actuator e validação da configuração de produção.
- Pipeline com PostgreSQL real, teste da imagem e promoção do mesmo artefato.
- Política de compatibilidade e preparação da publicação registradas em ADR.
