import { createBaseApi } from "@/lib/axios";
import { AxiosError, AxiosHeaders } from "axios";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { GET } from "./route";

vi.mock("@/lib/axios", () => ({
  createBaseApi: vi.fn(),
}));

const getMock = vi.fn();
const routeParams = { params: Promise.resolve({ id: "patient-1" }) };
const url = "http://localhost:3000/apae-geral/api/patients/patient-1/annual-registry/years-list";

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
  getMock.mockReset();
  vi.mocked(createBaseApi).mockResolvedValue({
    get: getMock,
  } as unknown as Awaited<ReturnType<typeof createBaseApi>>);
});

describe("GET /api/patients/[id]/annual-registry/years-list", () => {
  it("busca /years na API e retorna a lista com 200", async () => {
    const years = [2026, 2025];
    getMock.mockResolvedValueOnce({ data: years });

    const response = await GET(new Request(url), routeParams);

    expect(getMock).toHaveBeenCalledTimes(1);
    expect(getMock).toHaveBeenCalledWith("/patients/patient-1/annual-registry/years");
    expect(response.status).toBe(200);
    await expect(response.json()).resolves.toEqual(years);
  });

  it("converte o 404 da API em lista vazia com 200", async () => {
    getMock.mockRejectedValueOnce(buildAxiosError(404, { message: "Registro não encontrado" }));

    const response = await GET(new Request(url), routeParams);

    expect(response.status).toBe(200);
    await expect(response.json()).resolves.toEqual([]);
  });

  it.each([
    [{ message: "Serviço indisponível" }, "Serviço indisponível"],
    [{}, "Erro ao buscar anos"],
  ])("repassa o status 503 com a mensagem %s", async (data, message) => {
    getMock.mockRejectedValueOnce(buildAxiosError(503, data));

    const response = await GET(new Request(url), routeParams);

    expect(response.status).toBe(503);
    await expect(response.json()).resolves.toEqual({ message });
  });

  it.each([
    new AxiosError("Falha de rede", "ERR_NETWORK"),
    new Error("Falha inesperada"),
  ])("retorna 500 para $message", async (error) => {
    getMock.mockRejectedValueOnce(error);

    const response = await GET(new Request(url), routeParams);

    expect(response.status).toBe(500);
    await expect(response.json()).resolves.toEqual({ message: "Erro interno do servidor" });
  });
});
