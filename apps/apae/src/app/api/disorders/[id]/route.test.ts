import { beforeEach, describe, expect, it, vi } from "vitest";
import { AxiosError, AxiosHeaders } from "axios";
import { createBaseApi } from "@/lib/axios";
import { DELETE, GET, PUT } from "./route";

vi.mock("@/lib/axios", () => ({
  createBaseApi: vi.fn(),
}));

const id = "disorder-1";
const apiPath = `/disorders/${id}`;
const record = { id, name: "Déficit de atenção", hasPatient: false };
const apiErrorBody = { message: "Registro não encontrado", code: "NOT_FOUND" };

function buildRequest(method: string, body?: { name: string }) {
  return new Request(`http://localhost:3000/api${apiPath}`, {
    method,
    headers: body ? { "Content-Type": "application/json" } : undefined,
    body: body ? JSON.stringify(body) : undefined,
  });
}

function buildContext() {
  return { params: Promise.resolve({ id }) };
}

const getMock = vi.fn();
const putMock = vi.fn();
const deleteMock = vi.fn();

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(createBaseApi).mockResolvedValue({
    get: getMock,
    put: putMock,
    delete: deleteMock,
  } as unknown as Awaited<ReturnType<typeof createBaseApi>>);
});

describe.each([
  {
    method: "GET",
    run: () => GET(buildRequest("GET"), buildContext()),
    apiMock: getMock,
    apiArgs: [apiPath],
    apiResponse: { status: 200, data: record },
    fallback: "Erro ao buscar dados.",
  },
  {
    method: "PUT",
    run: () => PUT(buildRequest("PUT", { name: "déficit de atenção" }), buildContext()),
    apiMock: putMock,
    apiArgs: [apiPath, { name: "Déficit de atenção" }],
    apiResponse: { status: 200, data: record },
    fallback: "Erro ao atualizar dados.",
  },
  {
    method: "DELETE",
    run: () => DELETE(buildRequest("DELETE"), buildContext()),
    apiMock: deleteMock,
    apiArgs: [apiPath],
    apiResponse: { status: 204, data: "" },
    fallback: "Erro ao excluir dados.",
  },
])("$method /api/disorders/[id]", ({ run, apiMock, apiArgs, apiResponse, fallback }) => {
  it("chama a API com o id e retorna 200 com o corpo recebido", async () => {
    apiMock.mockResolvedValueOnce(apiResponse);

    const response = await run();

    expect(apiMock).toHaveBeenCalledWith(...apiArgs);
    expect(response.status).toBe(200);
    await expect(response.json()).resolves.toEqual(apiResponse.data);
  });

  it("repassa o status e o corpo completo do erro da API", async () => {
    const error = new AxiosError("Not Found", "ERR_BAD_REQUEST", undefined, undefined, {
      status: 404,
      statusText: "Not Found",
      headers: {},
      config: { headers: new AxiosHeaders() },
      data: apiErrorBody,
    });
    apiMock.mockRejectedValueOnce(error);

    const response = await run();

    expect(response.status).toBe(404);
    await expect(response.json()).resolves.toEqual(apiErrorBody);
  });

  it("retorna 500 com a mensagem do Axios quando a API não responde", async () => {
    apiMock.mockRejectedValueOnce(new AxiosError("Falha de rede", "ERR_NETWORK"));

    const response = await run();

    expect(response.status).toBe(500);
    await expect(response.json()).resolves.toEqual({ message: "Falha de rede" });
  });

  it("retorna 500 com a mensagem de fallback para um erro inesperado", async () => {
    apiMock.mockRejectedValueOnce(new Error("Falha inesperada"));

    const response = await run();

    expect(response.status).toBe(500);
    await expect(response.json()).resolves.toEqual({ message: fallback });
  });
});

it("PUT /api/disorders/[id] retorna 400 com os erros de validação sem chamar a API", async () => {
  const response = await PUT(buildRequest("PUT", { name: "" }), buildContext());

  expect(createBaseApi).not.toHaveBeenCalled();
  expect(response.status).toBe(400);
  await expect(response.json()).resolves.toEqual({
    errors: { formErrors: [], fieldErrors: { name: ["O nome é obrigatório."] } },
  });
});
