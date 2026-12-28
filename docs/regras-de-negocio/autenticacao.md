# Autenticação no APAE Geral
 
Este documento descreve o login, a sessão no front-end, a expiração da sessão e a recuperação de senha, com as respostas HTTP de cada passo. Os papéis e as regras por rota estão na [Matriz de acesso](../matriz-de-acesso.md).
 
Issues relacionadas: [#1031](https://github.com/IFPBEsp/APAE/issues/1031) (restrição de rotas por papel), [#1104](https://github.com/IFPBEsp/APAE/issues/1104) (testes da recuperação de senha) e [#1134](https://github.com/IFPBEsp/APAE/issues/1134) (perda de dados quando a sessão expira).
 
## Índice
 
- [Peças envolvidas](#peças-envolvidas)
- [Tokens e validades](#tokens-e-validades)
- [Fluxo 1: login](#fluxo-1-login)
- [Fluxo 2: requisições autenticadas e expiração da sessão](#fluxo-2-requisições-autenticadas-e-expiração-da-sessão)
- [Fluxo 3: recuperação de senha](#fluxo-3-recuperação-de-senha)
- [Campos do usuário: `primeiro_acesso` e `ativo`](#campos-do-usuário-primeiro_acesso-e-ativo)
- [Variáveis de ambiente](#variáveis-de-ambiente)
- [Pontos de atenção do comportamento atual](#pontos-de-atenção-do-comportamento-atual)
 
## Peças envolvidas
 
| Peça | Arquivo | Papel na autenticação |
|---|---|---|
| Navegador | `apps/apae/src/domains/auth/**` | Telas de login, recuperação e redefinição. Chama o BFF (login e demais rotas) ou a API direto (recuperação e redefinição). |
| `proxy.ts` | [`apps/apae/src/proxy.ts`](../../apps/apae/src/proxy.ts) | Roda antes de cada **página** (não das rotas `/api`). Redireciona conforme a presença do cookie `session` e o papel. |
| Rotas BFF | `apps/apae/src/app/api/**/route.ts` | Rodam no servidor Next. Leem o cookie `session` e repassam o token para a API. |
| Cliente HTTP do BFF | [`apps/apae/src/lib/axios.ts`](../../apps/apae/src/lib/axios.ts) | Coloca `Authorization: Bearer <token>` e apaga o cookie quando a API responde 401. |
| Cliente do navegador | [`apps/apae/src/lib/bff-client.ts`](../../apps/apae/src/lib/bff-client.ts) | Chama o BFF e, em 401, encerra a sessão e leva ao login. |
| API | `apps/api/src/main/java/br/org/apae/api/auth/**` | Emite e valida o JWT, faz a recuperação de senha. |
 
## Tokens e validades
 
| Token | Validade | Origem da validade | Onde é gerado |
|---|---|---|---|
| JWT de acesso | 24 h por padrão | Variável `JWT_EXPIRATION_HOURS` (propriedade `app.token.expiration-hours` em `application.yaml`) | [`JwtProvider`](../../apps/api/src/main/java/br/org/apae/api/auth/infrastructure/security/JwtProvider.java) |
| Token de recuperação de senha | 30 min | Constante `PASSWORD_RECOVERY_EXPIRATION_MINUTES` em [`AuthApplicationServiceImpl`](../../apps/api/src/main/java/br/org/apae/api/auth/application/internal/AuthApplicationServiceImpl.java). Não há variável de ambiente. | `AuthApplicationServiceImpl.requestPasswordRecovery` |
| Cookie `session` | Igual à do JWT | O BFF usa o `exp` do JWT como `Max-Age` do cookie | [`cookies.ts`](../../apps/apae/src/lib/cookies.ts) (`setSessionCookie`) |
 
### Conteúdo do JWT
 
- Assinado com HMAC-SHA256 usando `JWT_SECRET`.
- `iss`: `apae-api` (fixo em `application.yaml`).
- `sub`: o **e-mail** do usuário, mesmo quando o login foi feito com CPF.
- `role`: o papel (`ADMIN`, `APAE_GERAL`, `GESTAO_ESCOLAR` ou `ATENDIMENTO`).
- `exp`: momento da emissão + `JWT_EXPIRATION_HOURS`.
 
**Não há refresh token nem revogação.** Quando o JWT expira, o usuário precisa fazer login de novo. Até expirar, ele é aceito mesmo depois de logout, troca de senha ou inativação do usuário.
 
A cada requisição, a API busca o usuário pelo `sub` no banco e usa o papel **gravado no banco**, não o claim `role`. Consequências:
 
- Uma mudança de papel vale na API na hora. O front (`proxy.ts` e menu lateral), que lê o claim, só vê o papel novo depois de um novo login.
- Se o e-mail do usuário mudar, o `sub` deixa de ser encontrado e todas as requisições com o token antigo recebem 401.
 
## Fluxo 1: login
 
```mermaid
sequenceDiagram
    actor U as Usuário
    participant N as Navegador
    participant B as BFF POST /apae-geral/api/auth/login
    participant A as API POST /auth/signin
    participant DB as Banco
 
    U->>N: Informa e-mail ou CPF e senha
    N->>B: username, password
    alt Algum campo vazio
        B-->>N: 406 Todos os campos são obrigatórios
    end
    B->>A: username, password
    A->>DB: Busca usuário por CPF ou e-mail
    alt Usuário não existe, sem senha cadastrada ou senha errada
        A-->>B: 401 E-mail ou senha incorretos
        B-->>N: 401 Credenciais inválidas
    else Usuário inativo (ativo = false)
        A-->>B: 400 Falha na autenticação.
        B-->>N: 400 (mensagem repassada)
    else Papel GESTAO_ESCOLAR ou ATENDIMENTO
        A-->>B: 403 Usuário sem acesso ao APAE Geral.
        B-->>N: 403 (mensagem repassada)
    else Sucesso
        A-->>B: 200 token e role
        B->>B: Grava cookie session com Max-Age = exp do JWT
        B-->>N: 200 Login bem-sucedido e userId (e-mail)
        N->>N: Limpa rascunhos de outro usuário e grava apae_session_id
        N->>N: Vai para a página inicial
    end
```
 
### Ordem das verificações na API
 
1. `username` precisa passar na validação `@EmailOrCPF`. Se não passar, a API responde 400.
2. O usuário é buscado por CPF (se o texto tem formato de CPF) ou por e-mail.
3. A senha precisa estar cadastrada e bater com o hash BCrypt.
4. O `AuthenticationManager` do Spring Security autentica de novo. É aqui que um usuário com `ativo = false` é barrado.
5. O papel é conferido. `GESTAO_ESCOLAR` e `ATENDIMENTO` não recebem token.
6. O JWT é gerado.
 
### Respostas
 
| Situação | API `POST /auth/signin` | BFF `POST /api/auth/login` |
|---|---|---|
| `username` ou `password` vazio | (o BFF não chama a API) | `406` `Todos os campos são obrigatórios` |
| `username` não é e-mail nem CPF | `400` `Erro de validação`, com `fieldErrors` | `400` `Erro de validação` |
| Usuário não encontrado, sem senha cadastrada ou senha errada | `401` `E-mail ou senha incorretos` | `401` `Credenciais inválidas` |
| Usuário inativo, com a senha certa | `400` `Falha na autenticação.` | `400` `Falha na autenticação.` |
| Papel `GESTAO_ESCOLAR` ou `ATENDIMENTO` | `403` `Usuário sem acesso ao APAE Geral.` | `403` `Usuário sem acesso ao APAE Geral.` |
| Outra falha inesperada (inclusive na geração do token) | `400` `Falha na autenticação.` | `400` `Falha na autenticação.` |
| Sucesso | `200` `{ "token": "...", "role": "ADMIN" }` | `200` `{ "message": "Login bem-sucedido", "userId": "<e-mail>" }` e `Set-Cookie: session=...` |
 
### Cookie `session`
 
| Atributo | Valor |
|---|---|
| Valor | JSON `{ "accessToken": "<jwt>" }` |
| `HttpOnly` | Sim, o JavaScript do navegador não lê o token |
| `Secure` | Só quando `NODE_ENV=production` |
| `SameSite` | `Lax` |
| `Path` | `/` |
| `Max-Age` / `Expires` | Até o `exp` do JWT |
 
Depois do login, o navegador guarda o e-mail do usuário em `localStorage` (`apae_session_id`). Ele identifica o dono dos rascunhos do cadastro de paciente.
 
## Fluxo 2: requisições autenticadas e expiração da sessão
 
### Caminho de uma requisição
 
1. A tela chama `bffFetch("/apae-geral/api/...")`.
2. A rota BFF cria o cliente com `createBaseApi()`, que lê o cookie `session` e envia `Authorization: Bearer <token>`.
3. Na API, o `SecurityFilter` valida assinatura, emissor e `exp`, busca o usuário pelo `sub` e aplica as regras da [Matriz de acesso](../matriz-de-acesso.md).
 
| Situação na API | Resposta |
|---|---|
| Sem token | `401` `Token ausente, inválido ou expirado` |
| Token com assinatura inválida, emissor errado ou expirado | `401` `Token ausente, inválido ou expirado` |
| Token válido, mas o `sub` (e-mail) não existe mais | `401` `Token ausente, inválido ou expirado` |
| Papel sem permissão para a rota | `403` `Acesso negado: permissão insuficiente` |
| Tudo certo | Resposta normal da rota |
 
O `proxy.ts` **não valida o token**: ele só verifica se o cookie existe. Como o cookie expira junto com o JWT, isso costuma bastar. Regras do `proxy.ts`:
 
- Sem cookie numa página que não é pública: redireciona para `/auth/login`.
- Com cookie numa página pública (`/auth/login`, `/auth/recovery`, `/auth/reset-password`): redireciona para `/`.
- Em `/auth/register` com papel diferente de `ADMIN`: redireciona para `/`.
 
### Expiração ao navegar
 
Quando o JWT expira, o navegador descarta o cookie. Na próxima troca de página, o `proxy.ts` não encontra o cookie e redireciona para `/auth/login`, **sem mensagem** de sessão expirada. Os rascunhos no `localStorage` continuam lá.
 
### Expiração no meio de um formulário
 
```mermaid
sequenceDiagram
    actor U as Usuário
    participant N as Navegador
    participant B as Rota BFF
    participant A as API
 
    Note over N: O JWT e o cookie expiram enquanto o usuário preenche o formulário
    U->>N: Envia o formulário
    N->>B: bffFetch (o navegador já não envia o cookie)
    B->>A: Requisição sem Authorization
    A-->>B: 401 Token ausente, inválido ou expirado
    B->>B: Interceptor do axios apaga o cookie session
    B-->>N: 401
    N->>N: endSession com preserveDrafts = true
    Note over N: Apaga o cookie e apae_session_id e mantém os rascunhos
    N->>U: Redireciona para /apae-geral/auth/login?sessionExpired=true
    N->>U: Aviso: Sua sessão expirou. Entre novamente para continuar o cadastro
    U->>N: Faz login de novo
    alt Mesmo usuário
        N->>U: O rascunho do cadastro é restaurado
    else Outro usuário
        N->>N: Rascunhos do usuário anterior são apagados
    end
```
 
O que se perde e o que se mantém:
 
- **Mantido:** o que já estava salvo no rascunho do cadastro ou da edição de paciente (`localStorage`, chaves `apae_register_cache` e `apae_edit_cache_<id>`). O rascunho só é restaurado se o login for do mesmo usuário (mesmo e-mail).
- **Perdido:**
  - os arquivos anexados (laudo, documentos, comprovante de residência e foto), que não vão para o rascunho e precisam ser anexados de novo (ver [#1134](https://github.com/IFPBEsp/APAE/issues/1134));
  - a requisição que recebeu 401, que não é repetida: o usuário precisa enviar de novo;
  - os dados dos formulários que não usam rascunho (profissionais, agendamentos, etc.).
- O redirecionamento só acontece quando a chamada passa por `bffFetch` (com o padrão `redirectOnUnauthorized = true`) e a rota BFF repassa o status 401 da API. Uma rota BFF que transforme o 401 em outro status não leva o usuário ao login.
 
### Logout
 
O botão "Sair" do menu lateral chama `endSession()`, que apaga o cookie `session`, os rascunhos de paciente e o `apae_session_id`, e leva ao login. A API não é avisada: uma cópia do JWT continua válida até o `exp`.
 
## Fluxo 3: recuperação de senha
 
As telas `/auth/recovery` e `/auth/reset-password` chamam a API **direto do navegador**, com a URL de `NEXT_PUBLIC_API_URL`, sem passar pelo BFF. As duas rotas são públicas na API.
 
```mermaid
sequenceDiagram
    actor U as Usuário
    participant N as Navegador
    participant A as API
    participant DB as Banco
    participant S as Servidor SMTP
 
    U->>N: Informa o e-mail em /auth/recovery
    N->>A: POST /auth/password-recovery/request
    alt E-mail vazio ou inválido
        A-->>N: 400 Erro de validação
    else E-mail não cadastrado
        A-->>N: 200 mensagem genérica (nada é gravado)
    else E-mail cadastrado
        A->>DB: Grava o hash SHA-256 do token com expires_at = agora + 30 min
        alt SMTP não configurado
            A->>A: Log INFO SMTP não configurado. Envio de e-mail ignorado.
            A-->>N: 200 mensagem genérica (nenhum e-mail sai)
        else SMTP configurado e envio com falha
            A->>DB: Rollback, o token não fica gravado
            A-->>N: 500 Não foi possível enviar o e-mail de recuperação de senha.
        else Envio com sucesso
            A->>S: E-mail com APP_FRONTEND_RESET_PASSWORD_URL?token=...
            A-->>N: 200 mensagem genérica
        end
    end
    N->>U: Aviso: Se o e-mail existir, um link de recuperação foi enviado.
 
    U->>N: Abre o link do e-mail (/auth/reset-password?token=...)
    U->>N: Informa a nova senha e a confirmação
    N->>A: POST /auth/password-recovery/reset
    alt Validação, senhas diferentes, token inválido, já usado ou expirado
        A-->>N: 400 com a mensagem do caso
    else Sucesso
        A->>DB: Grava a nova senha (BCrypt) e primeiro_acesso = false
        A->>DB: Marca o token como usado (used = true, used_at)
        A-->>N: 200 Senha redefinida com sucesso.
    end
    N->>U: Aviso: Senha alterada com sucesso. e vai para o login
```
 
### `POST /auth/password-recovery/request`
 
Corpo: `{ "email": "..." }`.
 
| Situação | Resposta | Efeito |
|---|---|---|
| `email` vazio ou com formato inválido | `400` `Erro de validação`, com `fieldErrors` | Nenhum |
| E-mail não cadastrado | `200` `Se o e-mail estiver cadastrado, as instruções de recuperação foram enviadas.` | Nenhum. A resposta igual evita revelar quais e-mails existem. |
| E-mail cadastrado, SMTP não configurado | `200`, mesma mensagem | Token gravado. Nenhum e-mail é enviado. |
| E-mail cadastrado, envio pelo SMTP falha | `500` `Não foi possível enviar o e-mail de recuperação de senha.` | A transação é desfeita e o token não fica gravado |
| E-mail cadastrado, envio com sucesso | `200`, mesma mensagem | Token gravado e e-mail enviado |
 
Sobre o token:
 
- É formado por dois UUIDs aleatórios concatenados (72 caracteres) e vai no link `APP_FRONTEND_RESET_PASSWORD_URL?token=<token>`.
- Só o hash SHA-256 é gravado, na coluna `token_hash` da tabela `password_recovery_token`. O token em si não fica no banco nem no log.
- `expires_at` é o horário atual do servidor + 30 minutos.
- Um pedido novo **não invalida** os tokens anteriores do mesmo usuário. Todos valem até expirar ou ser usados.
- O usuário com `ativo = false` também pode pedir a recuperação.
 
### `POST /auth/password-recovery/reset`
 
Corpo: `{ "token": "...", "newPassword": "...", "confirmPassword": "..." }`.
 
As verificações seguem esta ordem:
 
| Situação | Resposta |
|---|---|
| `token` vazio, `newPassword` vazia ou com menos de 6 caracteres, ou `confirmPassword` vazia | `400` `Erro de validação`, com `fieldErrors` |
| `newPassword` diferente de `confirmPassword` | `400` `As senhas não coincidem.` |
| Nenhum token com esse hash | `400` `Token inválido.` |
| Token já usado | `400` `Token já utilizado.` |
| Token expirado | `400` `Token expirado.` |
| Sucesso | `200` `Senha redefinida com sucesso.` |
 
No sucesso, a senha é gravada com BCrypt, `primeiro_acesso` passa a `false` e o token é marcado como usado. Os outros tokens do usuário e os JWTs já emitidos continuam válidos.
 
### Como o front trata as respostas
 
- Os dois hooks (`use-password-recovery.ts` e `use-reset-password.ts`) usam `fetch`, que só lança erro em falha de rede, e não conferem `response.ok`. Por isso a tela de recuperação mostra sempre a mensagem de sucesso, e a de redefinição mostra `Senha alterada com sucesso.` e vai para o login **mesmo quando a API respondeu 400 ou 500**. O usuário só descobre o problema quando o login falha.
- Se o usuário abrir o link de redefinição já logado, o `proxy.ts` o redireciona para `/`, porque `/auth/reset-password` é uma página pública e o cookie existe.
- Como a chamada sai do navegador, a origem do front precisa estar em `CORS_ALLOWED_ORIGINS` quando a API está em outro domínio ou porta.
 
## Campos do usuário: `primeiro_acesso` e `ativo`
 
Os dois campos estão na tabela `apae_geral.usuarios` e são mapeados em [`User`](../../apps/api/src/main/java/br/org/apae/api/auth/domain/model/User.java).
 
### `primeiro_acesso` (migration V9)
 
`BOOLEAN NOT NULL DEFAULT FALSE`. Segundo o comentário da coluna, indica que o usuário de atendimento ainda precisa definir a senha no primeiro acesso.
 
| Quem altera | Para | Quando |
|---|---|---|
| Migration V9 | `true` | Profissionais de saúde já existentes com papel `ATENDIMENTO`, CPF preenchido e sem senha |
| Migration V10 | `false` | Usuários `ATENDIMENTO` sem cadastro de profissional, que passam a `APAE_GERAL` |
| API, no cadastro de profissional (`User.createProfessionalUser`) | `true` | Todo profissional novo nasce com papel `ATENDIMENTO`, sem senha e com `primeiro_acesso = true` |
| Função `apae_geral.definir_senha_primeiro_acesso(usuario_id, senha_hash)` (V9) | `false` | Grava a senha só se o usuário tiver `primeiro_acesso = true` e papel `ATENDIMENTO`. É `SECURITY DEFINER` e tem `EXECUTE` revogado de `PUBLIC`. Nenhum código deste repositório chama a função. Pelo filtro de papel, ela é feita para o produto usado pelos profissionais de atendimento. |
| API, na redefinição de senha (`User.updatePassword`) | `false` | Sempre que a senha é redefinida pelo fluxo de recuperação |
 
Quem lê: **ninguém no APAE Geral**. O login não consulta `primeiro_acesso`. Um profissional em primeiro acesso é barrado por não ter senha (401) e, mesmo com senha, pelo papel `ATENDIMENTO` (403).
 
Efeito colateral: um profissional em primeiro acesso pode usar a recuperação de senha do APAE Geral. Ele recebe o link, define a senha e fica com `primeiro_acesso = false` sem passar pela função acima. Continua sem acesso ao APAE Geral (403).
 
### `ativo` (migration V11)
 
`BOOLEAN NOT NULL DEFAULT TRUE`. No `User`, ele é o retorno de `isEnabled()`, que o Spring Security consulta no login.
 
Nenhum código deste repositório altera `usuarios.ativo`. Inativar um profissional (`PUT /professionals/{id}/inactivate`) muda `profissionais_da_saude.ativo`, que é **outra coluna** e não afeta o login. Hoje, `usuarios.ativo` só muda direto no banco ou por outro produto que use a mesma tabela.
 
O que um usuário com `ativo = false` consegue fazer:
 
| Ação | Resultado |
|---|---|
| Login com a senha certa | Barrado: `400` `Falha na autenticação.` |
| Login com a senha errada | `401` `E-mail ou senha incorretos`, porque a senha é conferida antes do `ativo`. A diferença entre 400 e 401 revela se a senha estava certa. |
| Usar um JWT emitido antes da inativação | **Continua com acesso** até o `exp`. O `SecurityFilter` busca o usuário, mas não confere `isEnabled()`. |
| Pedir recuperação e redefinir a senha | Permitido. A senha muda, mas o login continua barrado. |
 
## Variáveis de ambiente
 
### API (`apps/api/src/main/resources/application.yaml`)
 
| Variável | Propriedade | Padrão | Sem ela |
|---|---|---|---|
| `JWT_SECRET` | `app.token.secret` | Nenhum | A API não sobe (placeholder sem valor). O `.env.example` pede no mínimo 32 bytes e o [DOCKER_LOCAL.md](../docs-docker/DOCKER_LOCAL.md) tem o comando que gera o segredo. |
| `JWT_EXPIRATION_HOURS` | `app.token.expiration-hours` | `24` | O JWT e o cookie valem 24 h |
| `APP_FRONTEND_RESET_PASSWORD_URL` | `app.frontend.reset-password-url` | `http://localhost:3000/apae-geral/auth/reset-password` | O link do e-mail aponta para `localhost`. Obrigatória fora do ambiente local. |
| `MAIL_HOST` | `spring.mail.host` | Vazio | Nenhum e-mail é enviado (ver abaixo) |
| `MAIL_PORT` | `spring.mail.port` | `0` | Nenhum e-mail é enviado |
| `MAIL_USERNAME` | `spring.mail.username` | Vazio | Nenhum e-mail é enviado |
| `MAIL_PASSWORD` | `spring.mail.password` | Vazio | Nenhum e-mail é enviado |
| `MAIL_HEALTH_ENABLED` | `management.health.mail.enabled` | `false` | Sem efeito prático: a auto-configuração do health de e-mail está em `spring.autoconfigure.exclude`, então o `/actuator/health` não verifica o SMTP nem com `true` |
| `CORS_ALLOWED_ORIGINS` | `cors.allowed-origins` | `http://localhost:3000` | O navegador bloqueia a recuperação e a redefinição de senha quando o front está em outra origem não listada |
 
### Front-end (`apps/apae`)
 
| Variável | Onde | Padrão | Sem ela |
|---|---|---|---|
| `API_URL` | `lib/axios.ts` (BFF, no servidor) | Usa `NEXT_PUBLIC_API_URL` e, se faltar, `http://localhost:8090/apae-geral/api` | Em container, o BFF não alcança a API, porque `NEXT_PUBLIC_API_URL` é relativa lá |
| `NEXT_PUBLIC_API_URL` | `domains/auth/auth.api.ts` (recuperação e redefinição, no navegador) e reserva do `API_URL` | `http://localhost:8090/apae-geral/api` | O navegador chama `localhost:8090`. Por ser `NEXT_PUBLIC_`, o valor é fixado no build. |
| `NODE_ENV` | `lib/cookies.ts` | Definido pelo Next | Fora de `production`, o cookie `session` é gravado sem `Secure` |
 
### Sem SMTP configurado
 
O [`SmtpEmailSender`](../../apps/api/src/main/java/br/org/apae/api/notification/infrastructure/email/SmtpEmailSender.java) considera o SMTP configurado só quando **as quatro** variáveis estão preenchidas: `MAIL_HOST` e `MAIL_USERNAME` não vazios, `MAIL_PORT` maior que zero e `MAIL_PASSWORD` não vazio. Se faltar qualquer uma:
 
- a API registra `SMTP não configurado. Envio de e-mail ignorado.` em nível INFO e não lança erro;
- `POST /auth/password-recovery/request` responde `200` com a mensagem genérica, como se o e-mail tivesse saído;
- o token é gravado, mas não serve para nada: só o hash fica no banco e o token não aparece no log, então não há como concluir a redefinição;
- a tela mostra a mensagem de sucesso.
 
O `.env.example` já traz `MAIL_HOST` e `MAIL_PORT`, mas deixa `MAIL_USERNAME` e `MAIL_PASSWORD` vazios. Por isso, no ambiente local padrão, o e-mail **não** é enviado. Para testar a recuperação de ponta a ponta, preencha as quatro variáveis como descrito em [Envio de e-mails](../../README.md#envio-de-e-mails).
 
Com o SMTP configurado, uma falha no envio (servidor fora do ar, credencial errada) responde `500`, e o token não fica gravado.
 