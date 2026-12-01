import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { AxiosError, AxiosHeaders } from "axios";
import { NextRequest } from "next/server";
import { createBaseApi } from "@/lib/axios";
import { GET, POST } from "./route";

vi.mock("@/lib/axios", () => ({
  createBaseApi: vi.fn(),
}));

const url = "http://localhost:3000/api/vaccines";
const payload = { name: "Influenza" };
const vaccine = { id: "vaccine-1", ...payload, hasPatient: false };
const apiErrorBody = { message: "Serviço indisponível", code: "API_UNAVAILABLE" };

function buildPostRequest() {
  return new Request(url, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(payload),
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

describe("POST /api/vaccines", () => {
  it("repassa o corpo da requisição e retorna a vacina criada com status 201", async () => {
    postMock.mockResolvedValueOnce({ data: vaccine });

    const response = await POST(buildPostRequest());

    expect(postMock).toHaveBeenCalledWith("/vaccines", payload);
    expect(response.status).toBe(201);
    await expect(response.json()).resolves.toEqual(vaccine);
  });

  it("converte o 409 da API em 200 com a mensagem de duplicidade", async () => {
    postMock.mockRejectedValueOnce(buildAxiosError(409, { message: "Conflito" }));

    const response = await POST(buildPostRequest());

    expect(response.status).toBe(200);
    await expect(response.json()).resolves.toEqual({ message: "Vacina já existe" });
  });

  it("repassa o status e o corpo completo do erro da API", async () => {
    postMock.mockRejectedValueOnce(buildAxiosError(503, apiErrorBody));

    const response = await POST(buildPostRequest());

    expect(response.status).toBe(503);
    await expect(response.json()).resolves.toEqual(apiErrorBody);
  });

  it("mantém o status da API e usa a mensagem do Axios quando o corpo é nulo", async () => {
    postMock.mockRejectedValueOnce(buildAxiosError(503, null));

    const response = await POST(buildPostRequest());

    expect(response.status).toBe(503);
    await expect(response.json()).resolves.toEqual({ message: "Erro da API" });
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
      message: "Erro inesperado ao criar vacina",
    });
  });
});

describe("GET /api/vaccines", () => {
  afterEach(() => {
    vi.restoreAllMocks();
  });

  it("repassa name, page e size e devolve a resposta paginada com status 200", async () => {
    const page = {
      content: [vaccine],
      number: 1,
      size: 5,
      numberOfElements: 1,
      totalElements: 6,
      totalPages: 2,
      first: false,
      last: true,
      empty: false,
    };
    getMock.mockResolvedValueOnce({ data: page });

    const response = await GET(new NextRequest(`${url}?name=Influenza&page=1&size=5`));

    expect(getMock).toHaveBeenCalledWith("/vaccines", {
      params: { name: "Influenza", page: "1", size: "5" },
    });
    expect(response.status).toBe(200);
    await expect(response.json()).resolves.toEqual(page);
  });

  it("consulta a lista sem paginação quando a requisição não tem parâmetros", async () => {
    getMock.mockResolvedValueOnce({ data: [vaccine] });

    const response = await GET(new NextRequest(url));

    expect(getMock).toHaveBeenCalledWith("/vaccines", { params: {} });
    expect(response.status).toBe(200);
    await expect(response.json()).resolves.toEqual([vaccine]);
  });

  it("repassa o status e devolve apenas a mensagem do erro da API", async () => {
    getMock.mockRejectedValueOnce(buildAxiosError(503, apiErrorBody));

    const response = await GET(new NextRequest(url));

    expect(response.status).toBe(503);
    await expect(response.json()).resolves.toEqual({ message: apiErrorBody.message });
  });

  it("mantém o status da API e usa o fallback quando o corpo não contém mensagem", async () => {
    getMock.mockRejectedValueOnce(buildAxiosError(503, { code: "API_UNAVAILABLE" }));

    const response = await GET(new NextRequest(url));

    expect(response.status).toBe(503);
    await expect(response.json()).resolves.toEqual({ message: "Erro ao buscar vacinas" });
  });

  it("retorna 500 com a mensagem de busca quando a API não responde", async () => {
    getMock.mockRejectedValueOnce(new AxiosError("Falha de rede", "ERR_NETWORK"));

    const response = await GET(new NextRequest(url));

    expect(response.status).toBe(500);
    await expect(response.json()).resolves.toEqual({ message: "Erro ao buscar vacinas" });
  });

  it("registra o erro inesperado e retorna 500 com a mensagem de listagem", async () => {
    const log = vi.spyOn(console, "error").mockImplementation(() => {});
    getMock.mockRejectedValueOnce(new Error("Falha inesperada"));

    const response = await GET(new NextRequest(url));

    expect(log).toHaveBeenCalledWith("Erro ao buscar vacinas:", "Falha inesperada");
    expect(response.status).toBe(500);
    await expect(response.json()).resolves.toEqual({
      message: "Erro ao buscar a lista de vacinas.",
    });
  });
});
