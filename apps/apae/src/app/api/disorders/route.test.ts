import { beforeEach, describe, expect, it, vi } from "vitest";
import { AxiosError, AxiosHeaders } from "axios";
import { createBaseApi } from "@/lib/axios";
import { GET, POST } from "./route";

vi.mock("@/lib/axios", () => ({
  createBaseApi: vi.fn(),
}));

const disorder = { id: "disorder-1", name: "Déficit de atenção", hasPatient: false };
const apiErrorBody = { message: "Serviço indisponível", code: "API_UNAVAILABLE" };

function buildPostRequest(body = { name: "déficit de atenção" }) {
  return new Request("http://localhost:3000/api/disorders", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(body),
  });
}

function buildAxiosError(status: number, data: unknown) {
  return new AxiosError("Erro da API", "ERR_BAD_RESPONSE", undefined, undefined, {
    status,
    statusText: "Erro da API",
    headers: {},
    config: { headers: new AxiosHeaders() },
    data,
  });
}

const getMock = vi.fn();
const postMock = vi.fn();

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(createBaseApi).mockResolvedValue({
    get: getMock,
    post: postMock,
  } as unknown as Awaited<ReturnType<typeof createBaseApi>>);
});

describe("POST /api/disorders", () => {
  it("capitaliza a primeira letra do nome enviado à API e retorna 201", async () => {
    postMock.mockResolvedValueOnce({ data: disorder });

    const response = await POST(buildPostRequest());

    expect(postMock).toHaveBeenCalledWith("/disorders", { name: "Déficit de atenção" });
    expect(response.status).toBe(201);
    await expect(response.json()).resolves.toEqual(disorder);
  });

  it("retorna 400 com os erros de validação do corpo sem chamar a API", async () => {
    const response = await POST(buildPostRequest({ name: "" }));

    expect(createBaseApi).not.toHaveBeenCalled();
    expect(response.status).toBe(400);
    await expect(response.json()).resolves.toEqual({
      message: "Dados inválidos.",
      errors: { name: ["O nome é obrigatório."] },
    });
  });

  it("converte o 409 da API em 200 com a mensagem de duplicidade", async () => {
    postMock.mockRejectedValueOnce(buildAxiosError(409, { message: "Conflito" }));

    const response = await POST(buildPostRequest());

    expect(response.status).toBe(200);
    await expect(response.json()).resolves.toEqual({
      message: "Transtorno já existente, prosseguindo.",
    });
  });

  it("repassa o status e o corpo completo do erro da API", async () => {
    postMock.mockRejectedValueOnce(buildAxiosError(503, apiErrorBody));

    const response = await POST(buildPostRequest());

    expect(response.status).toBe(503);
    await expect(response.json()).resolves.toEqual(apiErrorBody);
  });

  it("retorna 500 com a mensagem do Axios quando a API não responde", async () => {
    postMock.mockRejectedValueOnce(new AxiosError("Falha de rede", "ERR_NETWORK"));

    const response = await POST(buildPostRequest());

    expect(response.status).toBe(500);
    await expect(response.json()).resolves.toEqual({ message: "Falha de rede" });
  });

  it("retorna 500 com a mensagem de fallback para um erro inesperado", async () => {
    postMock.mockRejectedValueOnce(new Error("Falha inesperada"));

    const response = await POST(buildPostRequest());

    expect(response.status).toBe(500);
    await expect(response.json()).resolves.toEqual({
      message: "Erro inesperado ao criar dados",
    });
  });
});

describe("GET /api/disorders", () => {
  it("retorna a lista da API com status 200", async () => {
    getMock.mockResolvedValueOnce({ data: [disorder] });

    const response = await GET();

    expect(getMock).toHaveBeenCalledWith("/disorders");
    expect(response.status).toBe(200);
    await expect(response.json()).resolves.toEqual([disorder]);
  });

  it("repassa o status e o corpo completo do erro da API", async () => {
    getMock.mockRejectedValueOnce(buildAxiosError(503, apiErrorBody));

    const response = await GET();

    expect(response.status).toBe(503);
    await expect(response.json()).resolves.toEqual(apiErrorBody);
  });

  it("retorna 500 com a mensagem do Axios quando a API não responde", async () => {
    getMock.mockRejectedValueOnce(new AxiosError("Falha de rede", "ERR_NETWORK"));

    const response = await GET();

    expect(response.status).toBe(500);
    await expect(response.json()).resolves.toEqual({ message: "Falha de rede" });
  });

  it("retorna 500 com a mensagem de fallback para um erro inesperado", async () => {
    getMock.mockRejectedValueOnce(new Error("Falha inesperada"));

    const response = await GET();

    expect(response.status).toBe(500);
    await expect(response.json()).resolves.toEqual({ message: "Erro ao buscar transtornos." });
  });
});
