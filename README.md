<p align="center">
  <img src="https://github.com/user-attachments/assets/be92f146-a67b-42bd-8d77-e4e1c02e581a" />
</p>

# APAE

Projeto em desenvolvimento, fruto de uma parceria entre o IFPB (Campus Esperança) e a APAE.

---

## Índice

- [APAE](#apae)
  - [Índice](#índice)
  - [Introdução](#introdução)
  - [Apresentação do Projeto](#apresentação-do-projeto)
    - [Como Executar](#como-executar)
      - [Outros Comandos Úteis](#outros-comandos-úteis)
      - [Credenciais do usuário para testes:](#credenciais-do-usuário-para-testes)
  - [Documentação](#documentação)
  - [Fluxo de Trabalho](#fluxo-de-trabalho)
    - [Convenção de Commits](#convenção-de-commits)
      - [Dicionário de Tipos](#dicionário-de-tipos)
      - [Dicionário de Escopo](#dicionário-de-escopo)
    - [Criação de Issues](#criação-de-issues)
    - [Criação de Branches](#criação-de-branches)
    - [Labels](#labels)
      - [Equipes](#equipes)
      - [Módulos](#módulos)
      - [Tipo de Tarefa](#tipo-de-tarefa)
      - [Prioridade](#prioridade)
      - [Complexidade](#complexidade)
      - [Planejamento](#planejamento)
      - [Outras Labels](#outras-labels)
      - [Labels Automáticas](#labels-automáticas)
      - [Labels em Desuso](#labels-em-desuso)
    - [Raia do Kanban](#raia-do-kanban)
  - [Configuração do Projeto](#configuração-do-projeto)
    - [Configuração de Ambiente](#configuração-de-ambiente)
    - [Variáveis de Ambiente (Opcional)](#variáveis-de-ambiente-opcional)
    - [Como configurar](#como-configurar)
    - [Envio de e-mails](#envio-de-e-mails)
    - [Segurança](#segurança)
    - [Observações](#observações)

---

## Introdução

Este repositório contém o APAE-Geral, sistema de gerenciamento de pacientes, profissionais e agendamentos da APAE. Ele faz parte de um conjunto de sistemas da instituição, que inclui também a gestão escolar. O projeto é desenvolvido em parceria com o IFPB (Campus Esperança).

---

## Apresentação do Projeto

### Como Executar

O projeto foi automatizado para rodar com o mínimo de comandos utilizando **pnpm Workspaces**. Siga os passos abaixo:

> **Nota para Windows:** Utilize **GitBash** para executar os comandos.
> 
> ℹ️ Algumas funcionalidades, como envio de e-mails, utilizam configuração opcional de variáveis de ambiente. Veja a seção [**Configuração do Projeto**](#configuração-do-projeto).

#### Pré-requisitos

- Docker com Docker Compose;
- Java 21;
- Node.js e pnpm;
- [Gitleaks](https://github.com/IFPBEsp/APAE-INFRA/blob/dev/docs/seguranca/gitleaks.md) v8.30.1+ (necessário para a verificação de segurança no hook de pré-commit).

#### Passo 1: Setup inicial

Instale todas as dependências do projeto:

```bash
cd APAE
pnpm install
cp .env.example .env
```

O `.env.example` não traz os segredos (`JWT_SECRET` e credenciais do MinIO): gere os seus
com o bloco do passo 2 de [DOCKER_LOCAL.md](docs/docs-docker/DOCKER_LOCAL.md#2-prepare-o-env-e-gere-os-segredos).
Sem eles, o `docker compose` não sobe. Nunca coloque valores de segredo no `.env.example`.

#### Passo 2: Preparar os serviços locais

Suba PostgreSQL e MinIO, aplique as migrations Flyway e insira os dados fictícios de desenvolvimento:

```bash
pnpm db:prepare
```

O PostgreSQL local cria somente o schema `apae_geral`, que é o schema de propriedade
deste produto. O desenvolvimento do APAE-Geral não depende dos schemas
`atendimento` ou `gestao_escolar`, nem do banco compartilhado no Neon.

#### Passo 3: Executar o projeto

Inicie backend e frontend no host. A infraestrutura continuará nos containers:

```bash
pnpm dev
```

Aguarde até que os serviços estejam prontos. O frontend estará acessível em
`http://localhost:3000/apae-geral` e a API em
`http://localhost:8090/apae-geral/api`.

---

#### Outros Comandos Úteis:

- `pnpm dev:infra`: Sobe PostgreSQL e MinIO e aplica as migrations.
- `pnpm dev:backend`: Executa apenas o backend (API).
- `pnpm dev:apae`: Executa apenas o frontend APAE-Geral.
- `pnpm db:migrate`: Aplica as migrations pendentes no PostgreSQL local.
- `pnpm db:seed`: Aplica as migrations e insere o seed fictício e idempotente.
- `pnpm db:prepare`: Prepara banco, seed e MinIO para o desenvolvimento.
- `pnpm docker:up`: Sobe todos os serviços definidos no Compose.
- `pnpm docker:down`: Para os containers e os remove da memória.
- `pnpm docker:drop`: Para os containers e apaga os volumes locais, incluindo os dados do banco.

#### Credenciais do usuário para testes:

- Email: `admin@teste.local`
- CPF: `000.000.001-91`
- Senha: `123456`

Todos os registros criados por esse seed são fictícios e destinados exclusivamente
ao desenvolvimento. O comando pode ser repetido sem duplicá-los.

---

## Documentação

- [Guia do backend](docs/docs-backend/DEVS_BACKEND_README.md)
- [Guia do frontend](docs/docs-frontend/DEVS_FRONTEND_README.md)
- [Arquitetura do frontend](docs/docs-frontend/REFACT_ARCHITECTURE.md)
- [Docker local](docs/docs-docker/DOCKER_LOCAL.md)
- [Diagrama ER do banco](docs/docs-database/ER-squema.svg)
- [Matriz de acesso](docs/matriz-de-acesso.md)
- [Autenticação: login, sessão e recuperação de senha](docs/regras-de-negocio/autenticacao.md)
- [Faltas e status ativo/inativo do paciente](docs/regras-de-negocio/faltas-e-status.md)
- [Qualidade com SonarQube](docs/docs-quality/SONARQUBE.md)
- [Regras de negócio de agendamentos](docs/regras-de-negocio/agendamentos.md)
- [Cadastro de paciente: etapas, rascunho, campos, registro anual, documentos e uploads](docs/regras-de-negocio/cadastro-de-paciente.md)
- [Testes E2E com Playwright](docs/docs-quality/TESTES_E2E.md)
- [Relatório da Tríade 2026.2](docs/relatorio-triade-2026.2/relatorio-triade-2026.2.md)

---

## Fluxo de Trabalho

### Convenção de Commits

Ao fazer um commit, siga o seguinte padrão:

    <tipo>[escopo]: <descrição>

    <Corpo Opcional>

Exemplo:

    feat[service]: adiciona login de usuário

**Observações:** Adicione o corpo do commit somente quando necessário para fornecer um contexto adicional para a alteração. Para adicionar uma quebra de linha na mensagem do commit pelo terminal, use "\n".

#### Dicionário de Tipos

- **feat**: Adição de uma nova funcionalidade ou recurso no projeto.
- **fix**: Correção de um bug ou problema.
- **chore**: Pequenas alterações de manutenção e ajustes.
- **refactor**: Refatoração de código sem adicionar novas funcionalidades ou corrigir bugs.
- **style**: Alterações na formatação do código, lint e outros (não afeta a funcionalidade).
- **docs**: Mudanças na documentação (exemplo: README).
- **test**: Modificações ou adição de testes.
- **perf**: Melhoria de desempenho.
- **ci**: Alterações relacionadas a CI/CD (GitHub Actions, Jenkins, etc.).
- **build**: Mudanças relacionadas a build e dependências.
- **revert**: Reversão de um commit anterior.
- **cleanup**: Remoção de códigos comentados ou trechos desnecessários.
- **remove**: Exclusão de arquivos ou funcionalidades obsoletas.

#### Dicionário de Escopo

**Backend:**

- **auth**: Relacionado à autenticação.
- **database**: Mudanças no banco de dados.
- **api**: Mudanças na API.
- **service**: Alterações na camada de serviços.
- **repository**: Mudanças na camada de repositório.
- **security**: Melhorias na segurança.
- **cache**: Implementação ou alterações no cache.

**Frontend:**

- **ui**: Alterações na interface do usuário.
- **componentes**: Modificações em componentes reutilizáveis.
- **layout**: Alterações no layout geral.
- **styles**: Ajustes de CSS, Tailwind, etc.
- **state**: Alterações no gerenciamento de estado.
- **router**: Alterações nas rotas da aplicação.
- **form**: Alterações em formulários.

**Infraestrutura:**

- **ci**: Alterações em CI/CD (GitHub Actions).
- **docker**: Ajustes em Docker e Docker Compose.

**Testes:**

- **integration**: Testes de integração.
- **e2e**: Testes de ponta a ponta (End-to-End).

### Criação de Issues

O título da issue começa com um prefixo que indica o tipo da tarefa:

- **[FEATURE]**: Nova funcionalidade.
- **[FIX]**: Correção de um bug.
- **[REFACTOR]**: Mudança no código sem alterar o comportamento.
- **[TEST]**: Criação ou ajuste de testes.
- **[DOCS]**: Mudanças na documentação.
- **[CHORE]**: Manutenção, configuração e ajustes gerais.

Exemplo:

    [FIX] Busca por nome diferencia maiúsculas de minúsculas

---

### Criação de Branches

Crie a branch pelo botão **Create a branch** na própria issue. O GitHub monta o nome no padrão abaixo:

    <número da issue>-<tipo>-<descrição>

Exemplo:

    1083-fix-busca-por-nome-diferencia-maiusculas-de-minusculas

Não use prefixos com barra, como `fix/` ou `feature/`.

### Labels

As **labels** organizam as **issues** por equipe, módulo, tipo, prioridade, complexidade e planejamento.

#### Equipes

- **backend**: Tarefas do backend.
- **frontend**: Tarefas do frontend.
- **database**: Tarefas de banco de dados (modelagem, migrations, otimizações).
- **QA**: Tarefas de análise de qualidade.
- **DevOps**: Tarefas de infraestrutura, CI/CD e Docker.
- **Refatoração**: Tarefas do squad de refatoração.
- **Tríade**: Tarefas da squad Tríade, responsável pelos módulos de pacientes, profissionais e agendamentos.

#### Módulos

- **pacientes**: Módulo de pacientes.
- **profissionais**: Módulo de profissionais.
- **agendamentos**: Módulo de agendamentos.

#### Tipo de Tarefa

- **feature**: Nova funcionalidade.
- **bug**: Correção de erro.
- **hotfix**: Correção urgente em produção.
- **enhancement**: Melhoria de funcionalidade existente.
- **Test**: Criação ou ajuste de testes.
- **documentation**: Documentação do projeto.
- **chore**: Manutenção e ajustes gerais que não são bug nem feature.
- **build**: Build e dependências.
- **release**: Preparação de uma nova versão.
- **poc**: Prova de conceito para avaliar ferramentas.

#### Prioridade

- **Alta**: Deve ser feita antes das demais.
- **Baixa**: Pode esperar as tarefas de maior prioridade.

#### Complexidade

A complexidade usa a sequência de Fibonacci. Quanto maior o número, maior o esforço e a incerteza da tarefa:

- **1**: Mudança pequena e direta.
- **2**: Tarefa simples, com pouca incerteza.
- **3**: Tarefa média.
- **5**: Tarefa grande ou com partes ainda incertas.
- **8**: Tarefa muito grande. Vale avaliar se dá para dividir.
- **13**: Grande demais para uma issue. Deve ser dividida.

#### Planejamento

- **Sprint - 1**, **Sprint - 2**, **Sprint - 3** e **Sprint - 4 (buffer)**: Sprint em que a issue foi planejada. A sprint 4 é reservada para atrasos.
- **Entrega 1** e **Entrega 2**: Marcos de entrega da fase inicial do projeto (2025).
- **mvp**: Tarefas da primeira versão do sistema em produção.
- **issue-pai**: Issue que agrupa outras issues menores.

#### Outras Labels

- **migration-destrutiva-aprovada**: Autoriza uma migration que apaga ou altera dados existentes.
- **horizontal**: Mudança que atravessa vários módulos, como releases e refatorações globais.
- **rebote**: Label pouco usada e sem significado definido. Evite usar em novas issues.
- **produto-cadastramento**: Tarefas de integração com o produto de cadastramento.
- **Treinamento**: Tarefas de treinamento para novos integrantes.

#### Labels Automáticas

Aplicadas pelo PR-Agent (workflow `.github/workflows/pr-agent.yml`) na revisão dos PRs:
- **Review effort 1/5**, **2/5** e **3/5**: Esforço estimado para revisar o PR.
- **Possible security concern**: Possível problema de segurança encontrado na revisão.

#### Labels em Desuso

As labels **mobile** e **web**, herdadas do modelo original do repositório, não se aplicam ao APAE-Geral e não devem ser usadas.

### Raia do Kanban

O Kanban é usado para organizar as **issues** no processo de desenvolvimento. As issues são movidas entre as seguintes raias:

- **Backlog**: Issues que estão sendo especificadas e preparadas para desenvolvimento.
- **Disponível para Desenvolvimento**: Issues prontas para os desenvolvedores pegarem e começarem a trabalhar.
- **Em Processo**: Issues que estão sendo trabalhadas pelos desenvolvedores.
- **Review**: Issues concluídas e aguardando revisão antes de avançar.
- **Represado**: Issues que estão bloqueadas ou dependendo de outras tarefas para avançar.
- **Aguardando PR**: Issues concluídas, aguardando revisão e aprovação via Pull Request (PR).
- **Homologação**: Issues em testes no ambiente de homologação.
- **Disponível para Deploy**: Issues prontas para produção, após revisão e testes.

---

## Configuração do Projeto

### Configuração de Ambiente

Este projeto automatiza a configuração inicial das variáveis de ambiente.
Ao rodar `pnpm run dev`, o script verifica a existência do arquivo `.env`.
Caso ele não exista, uma cópia será criada automaticamente a partir do `.env.example`.

**Nota:** O script nunca sobrescreverá um arquivo `.env` já existente.
Caso precise resetar as configurações, delete o `.env` manualmente, crie-o de novo gerando os segredos (passo 1 do setup) e execute o comando novamente. Não coloque valores de segredo no `.env.example`.

### Variáveis de Ambiente (Opcional)

O projeto utiliza variáveis de ambiente para configurar serviços externos, como envio de e-mails (SMTP), banco de dados e integrações.

**Importante:** A configuração dessas variáveis é opcional durante o desenvolvimento.  
O sistema funciona normalmente sem elas, porém funcionalidades como envio de e-mails não serão executadas.

---

### Como configurar

1. Copie o arquivo de exemplo:

```bash
cp .env.example .env
```

2. Preencha:

```env
MAIL_HOST=smtp.gmail.com
MAIL_PORT=587
MAIL_USERNAME=seu-email@gmail.com
MAIL_PASSWORD=sua_senha_de_app
APP_FRONTEND_RESET_PASSWORD_URL=http://localhost:3000/apae-geral/auth/reset-password
```

3. Agora pode seguir com a execução normal do projeto, indo para seção [**Como Executar**](#como-executar)

---

### Envio de e-mails

- Sem configuração: sistema funciona normalmente, mas não envia e-mails
- Com configuração: envio de e-mails ativo

---

### Segurança

Adicionar no `.gitignore`:

```gitignore
.env
```

---

### Observações

- Cada dev pode ter seu próprio `.env`
- SMTP é opcional
- Apenas necessário para testar envio de e-mails

---

![CodeRabbit Pull Request Reviews](https://img.shields.io/coderabbit/prs/github/IFPBEsp/APAE?utm_source=oss&utm_medium=github&utm_campaign=IFPBEsp%2FAPAE&labelColor=171717&color=FF570A&link=https%3A%2F%2Fcoderabbit.ai&label=CodeRabbit+Reviews)
