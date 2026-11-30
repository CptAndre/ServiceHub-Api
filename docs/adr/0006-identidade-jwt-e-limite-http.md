# ADR 0006: Identidade permanente no JWT e limite real do corpo HTTP

Data: 30 de novembro de 2026.
Status: implementado e validado localmente; promoção no Render separada.

## Problemas reproduzidos

O JWT usava o e-mail como sujeito. Após alteração desse endereço e reutilização
por outra conta do mesmo perfil, um token anterior ainda válido podia autenticar
como o novo titular. A checagem de perfil e conta ativa não distinguia as contas.

O filtro de tamanho consultava apenas `Content-Length`. Com tamanho desconhecido,
como em transferência chunked, um corpo acima do limite chegava à aplicação.

## Decisão

O sujeito do JWT passa a ser o ID persistente do usuário. `AccountPrincipal`
transporta esse ID. Login continua por e-mail; autenticação por token e acesso
ao usuário atual consultam o banco por ID. Conta ativa e perfis continuam sendo
reavaliados a cada requisição.

Tokens anteriores baseados em e-mail são rejeitados. Um fallback por e-mail
manteria o defeito durante a convivência; por isso os usuários precisam fazer
login novamente após a atualização. Rotas e corpos de cadastro/login permanecem
compatíveis e nenhuma alteração de schema é necessária.

O filtro HTTP rejeita antecipadamente um tamanho declarado acima do limite e
lê no máximo limite + 1 bytes para conferir o tamanho efetivo. Corpos aceitos
são repassados ao consumidor por um wrapper, sem perder conteúdo ou charset.
A decisão ocorre antes do MVC e da autenticação, preservando `413` e o contrato
ProblemDetail com `X-Request-Id`.

## Consequências e validação

Trocar o e-mail não muda a identidade de um token nem o transfere a outra conta.
O ID precisa continuar permanente na persistência. O formato interno do token
muda e exige novo login uma vez na atualização de 1.2.0 para 1.2.1.

O limite padrão de 1 MiB mantém o buffer por requisição limitado. Aumentar o
valor aumenta o custo de memória sob concorrência. A API atual recebe JSON;
uma futura entrada de arquivos grandes exige reavaliar a estratégia de leitura.

Os testes cobrem reutilização de e-mail, conta desativada, token anterior,
preservação de corpos e caracteres, e HTTP real com tamanho conhecido e chunked.
