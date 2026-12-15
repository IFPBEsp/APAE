# Guia do Front-end — APAE-Geral

Este guia documenta a arquitetura, as convenções, o fluxo BFF, a sessão/autenticação, a validação de formulários e os testes do front-end do **APAE-Geral**, localizado em `apps/apae` (pacote `agendamento` no monorepo `pnpm`).

Para regras detalhadas de fatiamento vertical por domínio e padrões de código interno, consulte também [REFACT_ARCHITECTURE.md](./REFACT_ARCHITECTURE.md).

---

## 1. Pré-requisitos e Setup

- **Node.js**: versão LTS (22+)
- **pnpm**: versão **10.10.0** (definida em `packageManager` no `package.json` da raiz)
- **Back-end e infraestrutura local** (Docker/PostgreSQL/MinIO + API Spring Boot): consulte [DOCKER_LOCAL.md](../docs-docker/DOCKER_LOCAL.md) e [DEVS_BACKEND_README.md](../docs-backend/DEVS_BACKEND_README.md)

### Instalar o pnpm

Via Corepack (recomendado, usa automaticamente a versão do `package.json`):

```bash
corepack enable
```

Ou via `npm`:

```bash
npm install -g pnpm@10.10.0
```

### Instalar dependências

Na raiz do repositório:

```bash
pnpm install
```

### Variáveis de ambiente

No servidor Next.js (`apps/apae/src/lib/axios.ts`), a URL base da API Spring Boot é resolvida nesta ordem:

1. `API_URL` (URL absoluta server-side, usada em produção/Docker)
2. `NEXT_PUBLIC_API_URL`
3. Fallback local padrão: `http://localhost:8090/apae-geral/api`

Para documentos, `createDocumentsAPI()` verifica `NEXT_PUBLIC_DOCUMENTS_API_URL` e, se ausente, reutiliza a URL base da API.

---

## 2. Comandos Principais

### A partir da raiz do monorepo

| Comando | O que faz |
| --- | --- |
| `pnpm dev:apae` | Sobe apenas o front-end Next.js (`apps/apae`) em modo desenvolvimento |
| `pnpm dev` | Sobe a infra Docker (`db`, `minio`, migrations), o back-end e o front-end |
| `pnpm test:front` | Executa a suíte unitária do front-end (Vitest) |
| `pnpm lint` | Executa o ESLint no pacote `agendamento` (`apps/apae`) |
| `pnpm build` | Gera o build de produção do Next.js (`next build`) |

### Usando `--filter` ou dentro de `apps/apae`

O nome do pacote em `apps/apae/package.json` é `agendamento`. Você pode executar comandos da raiz usando `--filter agendamento` ou entrando em `apps/apae`:

```bash
# Instalar dependência no front-end sem sair da raiz
pnpm add --filter agendamento <pacote>
pnpm add --filter agendamento -D <pacote-dev>

# Rodar comandos diretamente em apps/apae
cd apps/apae
pnpm dev          # next dev --turbopack
pnpm build        # next build
pnpm lint         # eslint
pnpm lint:fix     # eslint --fix
pnpm test         # vitest run
pnpm test:e2e     # playwright test
```

---

## 3. Visão Geral da Arquitetura

O front-end utiliza **Next.js 16 (App Router)**, **React 19**, **TypeScript**, **Tailwind CSS v4**, **React Hook Form + Zod** e **Vitest**.

```mermaid
flowchart LR
    Browser["Navegador (UI / Componentes / Hooks)"]
    BffClient["lib/bff-client.ts<br/>(bffFetch / bffFetchJson)"]
    Proxy["src/proxy.ts<br/>(Proteção de rotas via JWT)"]
    BffRoutes["app/api/**/route.ts<br/>(Rotas BFF Next.js)"]
    AxiosServer["lib/axios.ts<br/>(createBaseApi / createDocumentsAPI)"]
    Cookie["Cookie HTTP-only 'session'<br/>(lib/cookies.ts)"]
    Backend["API Spring Boot<br/>(apps/api)"]

    Browser -->|"Navegação de páginas"| Proxy
    Proxy -->|"Lê role do JWT"| Cookie
    Browser -->|"Chamadas de dados"| BffClient
    BffClient -->|"/apae-geral/api/..."| BffRoutes
    BffRoutes --> AxiosServer
    AxiosServer -->|"Lê accessToken"| Cookie
    AxiosServer -->|"Authorization: Bearer JWT"| Backend
```

### Estrutura real de `apps/apae/src`

```text
apps/apae/src/
├── proxy.ts                  # Proteção de rotas e verificação de role (ADMIN) no JWT
├── app/                      # Roteamento Next.js (App Router) + rotas BFF
│   ├── api/                  # Route Handlers BFF (absences, appointments, auth, patients, professionals, vaccines, ...)
│   ├── absence/              # Telas de faltas
│   ├── appointments/         # Listagem e detalhes de agendamentos
│   ├── auth/                 # Login, cadastro (admin), recuperação e redefinição de senha
│   ├── disorders/            # CRUD de transtornos
│   ├── patients/             # Cadastro em etapas, listagem, visualização, edição e documentos de pacientes
│   ├── professionals/        # Cadastro, listagem, visualização e edição de profissionais
│   ├── service-types/        # CRUD de tipos de atendimento
│   ├── vaccines/             # CRUD de vacinas
│   ├── layout.tsx
│   ├── page.tsx
│   └── globals.css
├── domains/                  # Lógica de negócio fatiada por domínio
│   ├── absences/
│   ├── appointments/
│   ├── auth/
│   ├── dashboard/
│   ├── disorders/
│   ├── documents/
│   ├── patients/
│   ├── professional/
│   ├── service-types/
│   └── vaccines/
├── components/               # Componentes globais reutilizáveis
│   ├── ui/                   # Primitivos (Radix / shadcn)
│   ├── shared/               # Componentes compartilhados entre domínios (ex.: DocumentUpload, Pagination)
│   ├── sidebar/              # Navegação lateral
│   ├── forms/
│   ├── buttons/
│   ├── documents/
│   └── creatable-multi-select/
├── lib/                      # Infraestrutura e utilitários compartilhados
│   ├── axios.ts              # Instâncias Axios server-side (createBaseApi, createDocumentsAPI)
│   ├── bff-client.ts         # Cliente HTTP browser -> BFF (bffFetch, bffFetchJson)
│   ├── bff-route-error.ts    # Tratamento padronizado de erros nas rotas BFF
│   ├── cookies.ts            # Leitura/escrita/remoção do cookie HTTP-only "session"
│   ├── session.ts            # Encerramento de sessão no cliente (endSession)
│   ├── personal-data.schema.ts # Schemas Zod compartilhados de dados pessoais (CPF, RG, nome, telefone)
│   ├── date.ts               # Parsing de data civil (parseCivilDate) e cálculo de idade
│   ├── formats.ts            # Formatação de CPF, telefone e strings
│   ├── routes.ts             # Itens de navegação da sidebar
│   ├── states.ts             # UFs brasileiras e normalização
│   ├── utils/
│   │   └── form-errors.ts    # Mapeamento de erros de validação do back-end para React Hook Form
│   └── validators/
│       └── cpf.ts
├── schemas/                  # Schemas Zod compartilhados entre domínios
│   └── shared/
│       ├── address.schema.ts
│       └── document.schema.ts
└── assets/                   # Imagens e recursos estáticos importados pelo app
```

---

## 4. `basePath` (`/apae-geral`) e Montagem de URLs

O arquivo `apps/apae/next.config.ts` configura:

```ts
const nextConfig: NextConfig = {
  output: "standalone",
  basePath: "/apae-geral",
  // ... redirects de URLs legadas
};
```

Por causa do `basePath: "/apae-geral"`, siga esta regra ao montar URLs:

| Contexto | Incluir `/apae-geral`? | Exemplo |
| --- | --- | --- |
| `<Link href="...">`, `router.push(...)`, `usePathname()` e `proxy.ts` | **Não** (Next.js adiciona automaticamente) | `router.push("/vaccines")` |
| `bffFetch(...)` / `bffFetchJson(...)` / `fetch(...)` no navegador | **Sim** (o `fetch` nativo não adiciona `basePath`) | `bffFetchJson("/apae-geral/api/vaccines")` |
| `window.location.assign(...)` / `window.location.href` | **Sim** | `window.location.assign("/apae-geral/auth/login")` |
| Chamadas server-side via `createBaseApi()` (`lib/axios.ts`) | **Não** (o `baseURL` já termina em `/apae-geral/api`) | `api.get("/vaccines")` |

---

## 5. Fluxo BFF, Sessão e Expiração de Token

O navegador **nunca** fala diretamente com a API Spring Boot nem tem acesso ao JWT via JavaScript. Toda comunicação passa pelo **BFF (Backend for Frontend)** implementado nos Route Handlers em `apps/apae/src/app/api/**/route.ts`.

### De onde vem o token usado pelas rotas BFF?

1. No login (`POST /apae-geral/api/auth/login` em `apps/apae/src/app/api/auth/login/route.ts`), o BFF envia as credenciais para `/auth/signin` na API Spring Boot.
2. A API retorna o JWT (`token`). O BFF decodifica a claim `exp` para calcular o tempo de vida e grava o cookie **`session`** via `setSessionCookie({ accessToken: token }, expiresAtSec)` (`apps/apae/src/lib/cookies.ts`), com `httpOnly: true`, `sameSite: "lax"`, `path: "/"` e `secure: true` em produção.
3. Em toda requisição subsequente para uma rota BFF, o navegador envia automaticamente o cookie `session` na mesma origem.
4. Dentro da rota BFF, `createBaseApi()` (`apps/apae/src/lib/axios.ts`, marcado com `"use server"`) registra um interceptor de request que chama `getTokenFromCookie()` (`lib/cookies.ts`) e adiciona automaticamente `Authorization: Bearer <accessToken>` na chamada para o back-end — exceto para rotas públicas de autenticação (`/auth/signin` e `/auth/password-recovery`).

### O que acontece quando o token expira?

1. A API Spring Boot rejeita a requisição com **HTTP `401 Unauthorized`**.
2. O interceptor de resposta em `apps/apae/src/lib/axios.ts` captura o status `401`, registra o aviso e chama `removeSessionCookie()` (`lib/cookies.ts`), removendo o cookie `session` no servidor.
3. A rota BFF repassa a resposta `401` ao navegador por meio de `handleBffRouteError(...)` (`apps/apae/src/lib/bff-route-error.ts`).
4. No cliente, `bffFetch` (`apps/apae/src/lib/bff-client.ts`) detecta `response.status === 401` (quando `redirectOnUnauthorized` é `true`, o padrão) e executa `endSession({ preserveDrafts: true })` (`apps/apae/src/lib/session.ts`).
5. `endSession` garante a remoção do cookie, encerra o identificador de sessão de rascunhos mantendo os rascunhos de formulário de paciente salvos (`preserveDrafts: true`) e redireciona o navegador para `/apae-geral/auth/login?sessionExpired=true`.

### Diagrama de sequência do fluxo BFF

```mermaid
sequenceDiagram
    autonumber
    actor User as Usuário / Componente
    participant ApiClient as domínio.api.ts + bffFetchJson<br/>(lib/bff-client.ts)
    participant BffRoute as Route Handler BFF<br/>(app/api/.../route.ts)
    participant Axios as createBaseApi()<br/>(lib/axios.ts)
    participant Cookie as Cookie HTTP-only 'session'<br/>(lib/cookies.ts)
    participant Backend as API Spring Boot<br/>(apps/api)

    User->>ApiClient: Dispara ação (ex.: listar/criar)
    ApiClient->>BffRoute: fetch("/apae-geral/api/recurso")<br/>(envia cookie 'session')
    BffRoute->>Axios: await createBaseApi()
    Axios->>Cookie: getTokenFromCookie()
    Cookie-->>Axios: accessToken (JWT)
    Axios->>Backend: HTTP com Authorization: Bearer JWT

    alt Token válido (2xx)
        Backend-->>Axios: 200 / 201 + JSON
        Axios-->>BffRoute: { data }
        BffRoute-->>ApiClient: NextResponse.json(data)
        ApiClient-->>User: Dados tipados
    else Token expirado ou inválido (401)
        Backend-->>Axios: 401 Unauthorized
        Axios->>Cookie: removeSessionCookie()
        Axios-->>BffRoute: Lança AxiosError (401)
        BffRoute-->>ApiClient: handleBffRouteError() -> 401
        ApiClient->>Cookie: endSession({ preserveDrafts: true })
        ApiClient-->>User: Redireciona para /apae-geral/auth/login?sessionExpired=true
    end
```

### Proteção de rotas (`src/proxy.ts`)

No Next.js 16, o arquivo `apps/apae/src/proxy.ts` intercepta a navegação de páginas (todas as rotas exceto `/api`, `_next/static`, `_next/image` e `.png`):

- **Rotas públicas**: `/auth/login`, `/auth/recovery`, `/auth/reset-password`.
- **Sem cookie `session` em rota privada**: redireciona para `/auth/login`.
- **Com cookie `session` em rota pública**: redireciona para `/`.
- **Rota restrita (`/auth/register`)**: decodifica o payload do JWT armazenado em `session` e lê a claim `role`; se for diferente de `"ADMIN"`, redireciona para `/`.

---

## 6. Passo a Passo: Como Criar uma Nova Rota BFF

Abaixo está o fluxo completo para expor um novo recurso do back-end no front-end (usando o padrão de `apps/apae/src/app/api/vaccines/`).

### Passo 1 — Criar o Route Handler em `apps/apae/src/app/api/`

Crie `apps/apae/src/app/api/<recurso>/route.ts`:

```ts
import { createBaseApi } from "@/lib/axios";
import { handleBffRouteError } from "@/lib/bff-route-error";
import { NextRequest, NextResponse } from "next/server";

export async function GET(request: NextRequest) {
  try {
    const api = await createBaseApi();
    const { searchParams } = new URL(request.url);
    const params = Object.fromEntries(searchParams.entries());

    const { data } = await api.get("/<recurso>", { params });
    return NextResponse.json(data);
  } catch (error) {
    return handleBffRouteError(error, "Erro ao buscar registros.");
  }
}

export async function POST(request: Request) {
  try {
    const body = await request.json();
    const api = await createBaseApi();
    const { data } = await api.post("/<recurso>", body);

    return NextResponse.json(data, { status: 201 });
  } catch (error) {
    return handleBffRouteError(error, "Erro inesperado ao criar registro.");
  }
}
```

Para rotas com parâmetro dinâmico (`apps/apae/src/app/api/<recurso>/[id]/route.ts`), lembre-se de que no Next.js 16 `params` é uma `Promise`:

```ts
import { createBaseApi } from "@/lib/axios";
import { handleBffRouteError } from "@/lib/bff-route-error";
import { NextResponse } from "next/server";

interface Params {
  params: Promise<{ id: string }>;
}

export async function GET(_request: Request, { params }: Params) {
  try {
    const { id } = await params;
    const api = await createBaseApi();
    const { data } = await api.get(`/<recurso>/${id}`);

    return NextResponse.json(data);
  } catch (error) {
    return handleBffRouteError(error, "Erro ao buscar registro.");
  }
}
```

> **Uploads (`multipart/form-data`)**: ao enviar `FormData` pelo navegador, `bffFetch` omite automaticamente o header `Content-Type: application/json` para que o navegador gere o `boundary`. Na rota BFF, leia o corpo com `await request.formData()` e envie via `createBaseApi()` (ou `createDocumentsAPI()` para o serviço de documentos).

### Passo 2 — Criar a chamada no arquivo `*.api.ts` do domínio

Em `apps/apae/src/domains/<dominio>/<dominio>.api.ts`, use `bffFetchJson` (ou `bffFetch` quando precisar inspecionar `Response` manualmente), sempre incluindo o `basePath` `/apae-geral`:

```ts
import { bffFetchJson } from "@/lib/bff-client";
import type { ExampleItem, CreateExamplePayload } from "./<dominio>.types";

const BASE_URL = "/apae-geral/api/<recurso>";

export async function fetchExampleById(id: string): Promise<ExampleItem> {
  return bffFetchJson<ExampleItem>(`${BASE_URL}/${id}`);
}

export async function createExample(payload: CreateExamplePayload): Promise<ExampleItem> {
  return bffFetchJson<ExampleItem>(BASE_URL, {
    method: "POST",
    body: JSON.stringify(payload),
  });
}
```

### Passo 3 — Consumir via Custom Hook do domínio

Chame a função de `<dominio>.api.ts` a partir de um hook em `apps/apae/src/domains/<dominio>/` (ex.: `use-<feature>.ts`), mantendo os componentes focados apenas em renderização.

### Passo 4 — Criar o teste unitário da rota BFF

Adicione `apps/apae/src/app/api/<recurso>/route.test.ts` mockando `@/lib/axios` (veja `apps/apae/src/app/api/vaccines/route.test.ts` como referência):

```ts
import { beforeEach, describe, expect, it, vi } from "vitest";
import { createBaseApi } from "@/lib/axios";
import { GET } from "./route";
import { NextRequest } from "next/server";

vi.mock("@/lib/axios", () => ({
  createBaseApi: vi.fn(),
}));

const getMock = vi.fn();

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(createBaseApi).mockResolvedValue({
    get: getMock,
  } as unknown as Awaited<ReturnType<typeof createBaseApi>>);
});

describe("GET /api/<recurso>", () => {
  it("repassa os dados retornados pela API", async () => {
    getMock.mockResolvedValueOnce({ data: [{ id: "1" }] });

    const response = await GET(new NextRequest("http://localhost:3000/api/<recurso>"));

    expect(getMock).toHaveBeenCalledWith("/<recurso>", { params: {} });
    expect(response.status).toBe(200);
    await expect(response.json()).resolves.toEqual([{ id: "1" }]);
  });
});
```

---

## 7. Validação de Formulários e Erros do Back-end

Os formulários usam **React Hook Form** com **Zod** (`@hookform/resolvers/zod`).

### Schemas Zod compartilhados

Reutilize os schemas compartilhados em vez de duplicar regras de validação nos domínios:

- **`apps/apae/src/lib/personal-data.schema.ts`**: `cpfSchema`, `nomeCompletoSchema`, `rgSchema` e `telefoneSchema`
- **`apps/apae/src/schemas/shared/address.schema.ts`**: validação de endereço (CEP, UF, cidade, bairro, rua, número)
- **`apps/apae/src/schemas/shared/document.schema.ts`**: validação de tipo (PDF, imagens, DOCX) e tamanho máximo (10 MB) para upload de documentos

### Mapeamento de erros de validação do back-end

Quando a API retorna erro de validação (`ValidationErrorResponse` no formato `{ message?: string, fields?: Array<{ field: string, message: string }> }`), use `handleBackendValidationErrors` (`apps/apae/src/lib/utils/form-errors.ts`) para associar cada erro ao campo correspondente do formulário:

```ts
import {
  handleBackendValidationErrors,
  professionalFieldMap,
} from "@/lib/utils/form-errors";

if (!response.ok) {
  handleBackendValidationErrors(body, form.setError, professionalFieldMap);
}
```

A função normaliza campos aninhados (ex.: `address.cep` → `cep`), aplica mapeamentos padrão (`fullName` → `name`, `contact` → `phone`, `familyIncome` → `householdIncome`) e aceita um `fieldMap` opcional para diferenças específicas de cada formulário (como `professionalFieldMap`).

---

## 8. Testes

### Testes unitários (Vitest)

A configuração fica em `apps/apae/vitest.config.ts` (ambiente `jsdom`, setup em `vitest.setup.ts` e alias `@` apontando para `./src`).

- **Onde ficam os arquivos**: colocalizados junto ao código testado, com sufixo `*.test.ts` ou `*.test.tsx`:
  - Rotas BFF: `apps/apae/src/app/api/<recurso>/route.test.ts`
  - Domínios (schemas, hooks, componentes): `apps/apae/src/domains/<dominio>/**/*.test.ts(x)`
  - Utilitários e schemas compartilhados: `apps/apae/src/lib/**/*.test.ts` e `apps/apae/src/schemas/**/*.test.ts`
- **Como rodar**:

```bash
# Da raiz do monorepo (roda todos os testes unitários do front-end)
pnpm test:front

# Dentro de apps/apae
cd apps/apae
pnpm test                                 # Execução única (vitest run)
pnpm test src/app/api/vaccines            # Executa apenas uma pasta ou arquivo
pnpm exec vitest                          # Modo watch durante o desenvolvimento
```

### Testes ponta a ponta (Playwright)

Os testes E2E ficam configurados em `apps/apae/playwright.config.ts` (use `.env.e2e.example` como base) e podem ser executados em `apps/apae` com:

```bash
pnpm test:e2e
```
