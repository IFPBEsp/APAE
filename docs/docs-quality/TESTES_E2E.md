# Testes E2E com Playwright

Este documento explica como configurar e executar localmente os testes de ponta a ponta (E2E) do frontend APAE-Geral, escritos com [Playwright](https://playwright.dev/).

Hoje a suíte cobre o cadastro de paciente com dois casos. Cada um preenche as seis etapas, envia o formulário e verifica o resultado, passando por todo o sistema: front, BFF, API, banco e MinIO.

| Caso | O que cobre |
|---|---|
| **CT-PAC-01 — Cadastrar paciente completo** | Todos os campos, inclusive os opcionais: NIS, RG com órgão e data de emissão, cópias de CPF, RG e certidão, certidão com matrícula (32 dígitos), dois parentes (um falecido) e remoção de parente, complemento, "Sem número?", comprovante de residência, BPC "Sim", paciente e aluno. Confere também o JSON enviado na parte `patient` e as partes de arquivo do multipart |
| **CT-PAC-02 — Responsável reside com o paciente** | Caminhos que não cabem no mesmo envio do CT-PAC-01: endereço do paciente preenchido a partir do endereço do responsável (com "Sem número?"), certidão do modelo antigo (cartório, livro e folha), cadastro apenas como aluno, sem foto e sem campos opcionais |

## 1. Pré-requisitos

* **Node.js** e **pnpm**, com as dependências instaladas (`pnpm install` na raiz).
* **Docker** (e Docker Compose), para o PostgreSQL e o MinIO.
* **JDK 21**, para a API. O backend usa o Maven Wrapper (`mvnw`), então não é preciso instalar o Maven.

Na primeira vez, instale o navegador usado pelos testes:

```
cd apps/apae
pnpm exec playwright install chromium
```

## 2. Preparar o ambiente

Os testes **não sobem a aplicação sozinhos**: a API e o front precisam estar rodando antes. A partir da raiz do repositório:

1. Suba o banco e o MinIO, aplique as migrations e insira os dados de desenvolvimento:

   ```
   pnpm db:prepare
   ```

   O seed local cria o que o teste precisa: o usuário `admin@teste.local` (cargo `APAE_GERAL`) e ao menos uma vacina, um transtorno e uma área de atendimento.

2. Em um terminal, suba a API (porta `8090`):

   ```
   pnpm dev:backend
   ```

3. Em outro terminal, suba o front (porta `3000`):

   ```
   pnpm dev:apae
   ```

Antes de rodar os testes, confirme que <http://localhost:3000/apae-geral> abre no navegador.

## 3. Variáveis de ambiente (opcional)

Os valores padrão já apontam para o ambiente local, então este passo só é necessário se algo for diferente na sua máquina. Para mudar algum valor, copie o exemplo e edite:

```
cd apps/apae
cp .env.e2e.example .env.e2e
```

| Variável | Padrão | Uso |
|---|---|---|
| `E2E_BASE_URL` | `http://localhost:3000/apae-geral` | Endereço do front usado pelo teste |
| `E2E_API_URL` | `http://localhost:8090/apae-geral/api` | Endereço da API, usado para excluir o paciente criado |
| `E2E_USER` | `admin@teste.local` | Usuário do login automático |
| `E2E_PASSWORD` | `123456` | Senha do login automático |
| `E2E_ALLOW_REMOTE` | vazio | Veja o aviso abaixo |

O `.env.e2e` está no `.gitignore` e não deve ser commitado.

> ⚠️ **Proteção contra ambiente remoto:** a execução é bloqueada se `E2E_BASE_URL` ou `E2E_API_URL` não usarem `localhost` ou `127.0.0.1`, porque o teste cria e exclui pacientes. Só defina `E2E_ALLOW_REMOTE=true` se tiver certeza de que pode gravar dados naquele ambiente.

## 4. Executar

Dentro de `apps/apae`:

```
pnpm test:e2e
```

O resultado esperado é `3 passed`. O primeiro teste é o `auth.setup.ts`, que faz login e salva a sessão em `tests/e2e/.auth/apae-geral.json`. Os demais são os casos CT-PAC-01 e CT-PAC-02, que reaproveitam essa sessão.

Para verificar se o teste é estável (sem falhas intermitentes), rode três vezes seguidas:

```
pnpm test:e2e --repeat-each=3 --workers=1
```

Para acompanhar o navegador durante a execução:

```
pnpm test:e2e --headed
```

### Relatório, trace e vídeo

Cada execução gera um relatório HTML. Para abri-lo:

```
pnpm exec playwright show-report
```

Para ver o teste passo a passo (capturas de cada ação, requisições de rede e console), rode com trace e abra o trace pelo relatório:

```
pnpm test:e2e --trace on
```

A gravação de vídeo não vem ligada. Para gerar um vídeo como evidência de um PR, adicione temporariamente ao `use` do `playwright.config.ts`:

```ts
video: { mode: "on", size: { width: 1280, height: 720 } },
```

O arquivo fica em `test-results/<nome-do-teste>/video.webm` e também aparece no relatório. Desfaça a alteração antes de commitar.

## 5. Dados criados pelo teste

Cada caso cria um paciente real, com CPF (e, no CT-PAC-01, RG) gerado a cada execução para não colidir com execuções anteriores: o RG é único no banco mesmo após a exclusão lógica. Ao final, o `afterEach` exclui esse paciente (exclusão lógica via `PATCH` na API), mesmo que alguma verificação tenha falhado depois do envio.

## 6. Estrutura dos arquivos

Todos os caminhos são relativos a `apps/apae`.

| Caminho | Conteúdo |
|---|---|
| `playwright.config.ts` | Configuração: URL base, projetos `setup` e `chromium`, proteção contra ambiente remoto |
| `tests/e2e/auth.setup.ts` | Login e gravação da sessão |
| `tests/e2e/cadastro-paciente.spec.ts` | Os casos CT-PAC-01 e CT-PAC-02, com um `test.step` por etapa |
| `tests/e2e/pages/` | Page objects, um por etapa do cadastro |
| `tests/e2e/fixtures/` | Massa de dados de cada caso, geradores de CPF e RG, foto e PDF usados nos uploads |
| `tests/e2e/helpers/` | Login, leitura do token da sessão e exclusão do paciente criado |

## 7. Problemas comuns

* **`net::ERR_CONNECTION_REFUSED` em `localhost:3000`:** o front não está rodando. Suba com `pnpm dev:apae` (passo 2).
* **Erro no `afterEach` (`fetch failed` ou `Não foi possível buscar o paciente para limpeza E2E`):** a API não está rodando ou não está em `E2E_API_URL`. Suba com `pnpm dev:backend` e confira se o paciente de teste ficou ativo na listagem.
* **Login falha no `auth.setup.ts`:** o usuário do seed não existe no banco. Rode `pnpm db:prepare` de novo.
* **`Execução E2E bloqueada`:** `E2E_BASE_URL` ou `E2E_API_URL` apontam para um endereço remoto. Veja o aviso da seção 3.
* **Navegador não encontrado:** rode `pnpm exec playwright install chromium`.
