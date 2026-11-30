# Diagnóstico do checkpoint final

Data: 14 de novembro de 2026. Base da revisão: commit `e1bab15`.
Escopo: requisitos explícitos da Aula 16 e validação local da versão 1.2.0.

O Mapa de Construção e o frontend de referência não foram distribuídos ao aluno.
Não foi atribuída cobertura inventada aos critérios RN01–RN13 nem aos tipos ou
caminhos exclusivos desses materiais. Hospedagem no Render está adiada por decisão
do aluno. A aula pode ser preparada e demonstrada localmente.

## Diferenças identificadas e tratadas

| Ponto | Antes | Resultado |
| --- | --- | --- |
| Erros | ApiError e application/json | ProblemDetail no MVC e filtros, com status/headers preservados e extensões compatíveis |
| Publicação | providerId/prestadorId obrigatório no corpo | Prestador identificado pelo token; campos de propriedade ausentes do DTO REST |
| Respostas | providerId e totalPrice ausentes | Nomes em inglês acrescentados; nomes portugueses mantidos |
| Avaliações | GET exigia token | Consulta pública; criação continua protegida |
| Demonstração | Porta 8080, CORS sem 5173 e sem /docs | Porta externa 8090, origens explícitas incluindo 5173 e Swagger em /docs |
| Banco no Compose | PostgreSQL 15 | PostgreSQL 16 com volume separado e recuperação/exportação do volume antigo documentada |
| Evidência | Roteiro anterior não verificava os 15 passos | Roteiro local de 15 passos, tipos de erro, relatório sem credenciais e artifact no CI |

## Evidência disponível

- `clean verify`: 102 testes, zero falhas, erros ou testes ignorados, com
  PostgreSQL 18.6 temporário. A configuração de testes aceita também PostgreSQL 16
  via Testcontainers; Docker não estava disponível nesta validação local.
- JAR `prod`: 15 passos locais aprovados, saúde, Swagger, OpenAPI, CORS,
  autenticação, GraphQL, métricas restritas a ADMIN e privacidade dos logs.
  [Relatório local e hash do JAR](evidencias/aula16-checkpoint-local.json).
- Casos de segurança: um providerId diferente no corpo não troca a autoria;
  usuário sem token recebe 401, CLIENT publicando recebe 403 e avaliação antes da
  conclusão recebe 409. O teste de regressão também verifica erro 413 no filtro.
- O teste de schema compara colunas, constraints, índices e comentários com o SQL
  integral do professor. Nenhuma migration antiga foi alterada.
- O CI do commit de base passou nos três jobs. O CI **destas alterações** só poderá
  ser comprovado após o próximo commit/push. A construção Docker, a persistência
  depois de reiniciar o Compose e a restauração 15→16 não foram executadas aqui.

A evidência do roteiro é própria. Ela não afirma que o frontend oficial foi
executado. A URL de loopback no relatório pertence ao ambiente temporário da prova.

## Prova de teste para a apresentação

O teste `Aula16CheckpointIntegrationTest#reviewOfPendingRequestReturns409` protege
a regra de avaliação após conclusão, chamada RN09 no slide 22. A prova de mutação
desabilita essa condição somente numa cópia temporária, executa o teste com
PostgreSQL real: o teste falhou, como esperado, pela mudança de 409 para 201.
A regra do código de trabalho foi preservada.
[Evidência da prova executada](evidencias/aula16-mutacao-avaliacao.json).

## Limitações e caminho de resolução

| Limitação | Motivo | Impacto | Caminho |
| --- | --- | --- | --- |
| Mapa e frontend oficial indisponíveis | Materiais não distribuídos | Contrato exato e checklist completo não certificáveis | Comparar e executar quando o professor fornecer |
| Alerta WS-2026-0134 em Jackson YAML 2 | Correção não incorporada à linha usada pelo Swagger | Biblioteca contém parser afetado; uso atual emprega fábrica não afetada | Acompanhar correção/migração, conforme ADR 0004 |
| Sem limite de taxa no login | Não implementado nesta etapa | Não há proteção de taxa contra tentativas repetidas | Definir política e aplicar filtro/gateway com testes de 429 |
| Sem coletor e alertas externos | Preparação local, sem ambiente contínuo | Métricas dependem do processo e de consulta manual | Configurar coleta e alertas quando houver ambiente |
| H2 opcional em execução local comum | Conveniência de desenvolvimento | Não comprova SQL PostgreSQL | Usar as variáveis de PostgreSQL real ou Testcontainers; CI exige banco real |
| Campos de resposta duplicados | Compatibilidade de clientes existentes | Respostas maiores e dois nomes para alguns valores | Remover somente em mudança principal planejada |

## Entrega e apresentação

As decisões estão nos cinco ADRs. [O diagrama](arquitetura.md) e
[o roteiro](banca.md) apoiam a defesa. Data e duração da banca dependem do AVA.
Após revisar e commitar estas mudanças, conferir CI verde e acesso do professor,
criar a tag `etapa-final` no commit exato da entrega. Vídeo e relatório oficial não
foram fabricados para substituir os materiais ou a apresentação.
