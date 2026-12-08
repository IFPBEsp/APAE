import { createBaseApi } from "@/lib/axios";
import { AxiosError, AxiosHeaders } from "axios";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { POST } from "./route";

vi.mock("@/lib/axios", () => ({
  createBaseApi: vi.fn(),
}));

const postMock = vi.fn();
const routeParams = { params: Promise.resolve({ id: "patient-1" }) };
const url = "http://localhost:3000/apae-geral/api/patients/patient-1/annual-registry";

function buildAxiosError(status: number, data: unknown) {
  return new AxiosError("Erro da API", "ERR_BAD_RESPONSE", undefined, undefined, {
    status,
    statusText: "Erro da API",
    headers: {},
    config: { headers: new AxiosHeaders() },
    data,
  });
}

beforeEach(() => {
  postMock.mockReset();
  vi.mocked(createBaseApi).mockResolvedValue({
    post: postMock,
  } as unknown as Awaited<ReturnType<typeof createBaseApi>>);
});

const payload = { year: 2026, bpc: false };

function buildRequest() {
  return new Request(url, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(payload),
  });
}

describe("POST /api/patients/[id]/annual-registry", () => {
  it("encaminha o registro à API e retorna o registro criado com 201", async () => {
    const registry = { id: "registry-1", ...payload };
    postMock.mockResolvedValueOnce({ data: registry });

    const response = await POST(buildRequest(), routeParams);

    expect(postMock).toHaveBeenCalledTimes(1);
    expect(postMock).toHaveBeenCalledWith("/patients/patient-1/annual-registry", payload);
    expect(response.status).toBe(201);
    await expect(response.json()).resolves.toEqual(registry);
  });

  it("retorna 409 com a mensagem de ano duplicado", async () => {
    postMock.mockRejectedValueOnce(buildAxiosError(409, { message: "Conflito" }));

    const response = await POST(buildRequest(), routeParams);

    expect(response.status).toBe(409);
    await expect(response.json()).resolves.toEqual({
      message: "Já existe um registro para este ano.",
    });
  });

  it("repassa o status do backend e mantém os detalhes em texto", async () => {
    const errorBody = { message: "Serviço indisponível" };
    postMock.mockRejectedValueOnce(buildAxiosError(503, errorBody));

    const response = await POST(buildRequest(), routeParams);

    expect(response.status).toBe(503);
    await expect(response.json()).resolves.toEqual({
      message: "Erro ao criar registro no backend",
      details: JSON.stringify(errorBody),
    });
  });

  it.each([
    new AxiosError("Falha de rede", "ERR_NETWORK"),
    new Error("Falha inesperada"),
  ])("retorna 500 para $message", async (error) => {
    postMock.mockRejectedValueOnce(error);

    const response = await POST(buildRequest(), routeParams);

    expect(response.status).toBe(500);
    await expect(response.json()).resolves.toEqual({
      message: "Erro interno de conexão.",
      details: error.message,
    });
  });
});
