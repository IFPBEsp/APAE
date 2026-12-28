import { beforeEach, describe, expect, it, vi } from "vitest";

vi.mock("./session", () => ({
  endSession: vi.fn(),
}));

import { bffFetch, bffFetchJson } from "./bff-client";
import { endSession } from "./session";

type BffError = Error & { status: number; data: unknown };

const fetchMock = vi.fn();
const endSessionMock = vi.mocked(endSession);

function jsonResponse(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

function lastFetchInit(): RequestInit {
  return fetchMock.mock.calls[0][1];
}

async function captureError(promise: Promise<unknown>): Promise<BffError> {
  try {
    await promise;
  } catch (error) {
    return error as BffError;
  }
  throw new Error("Era esperado que a requisição lançasse uma exceção");
}

beforeEach(() => {
  fetchMock.mockReset();
  fetchMock.mockImplementation(() => Promise.resolve(jsonResponse({})));
  endSessionMock.mockReset();
  vi.stubGlobal("fetch", fetchMock);
});

describe("bffFetch", () => {
  describe("Content-Type", () => {
    it("define application/json quando o corpo é JSON", async () => {
      await bffFetch("/api/pacientes", {
        method: "POST",
        body: JSON.stringify({ nome: "Ana" }),
      });

      expect(lastFetchInit().headers).toEqual({
        "Content-Type": "application/json",
      });
    });

    it("não define Content-Type e envia o mesmo FormData", async () => {
      const formData = new FormData();
      formData.append("arquivo", new Blob(["conteudo"]), "laudo.pdf");

      await bffFetch("/api/documentos", { method: "POST", body: formData });

      const init = lastFetchInit();
      expect(init.headers).not.toHaveProperty("Content-Type");
      expect(init.body).toBe(formData);
    });

    it("mantém headers adicionais com FormData, sem Content-Type", async () => {
      const formData = new FormData();

      await bffFetch("/api/documentos", {
        method: "POST",
        body: formData,
        headers: { "X-Origem": "cadastro" },
      });

      expect(lastFetchInit().headers).toEqual({ "X-Origem": "cadastro" });
    });
  });

  describe("repasse ao fetch", () => {
    it("repassa caminho, método, corpo, headers adicionais e signal", async () => {
      const controller = new AbortController();
      const body = JSON.stringify({ id: 1 });

      await bffFetch("/api/vacinas/1", {
        method: "PUT",
        body,
        headers: { "X-Origem": "teste" },
        signal: controller.signal,
      });

      expect(fetchMock).toHaveBeenCalledTimes(1);
      expect(fetchMock).toHaveBeenCalledWith("/api/vacinas/1", {
        method: "PUT",
        body,
        headers: {
          "X-Origem": "teste",
          "Content-Type": "application/json",
        },
        signal: controller.signal,
      });
    });

    it("não repassa redirectOnUnauthorized ao fetch", async () => {
      await bffFetch("/api/pacientes", { redirectOnUnauthorized: false });

      expect(lastFetchInit()).not.toHaveProperty("redirectOnUnauthorized");
    });

    it("devolve a resposta recebida do fetch", async () => {
      const response = jsonResponse({ ok: true });
      fetchMock.mockResolvedValueOnce(response);

      await expect(bffFetch("/api/pacientes")).resolves.toBe(response);
    });
  });

  describe("status da resposta", () => {
    it("encerra a sessão em 401", async () => {
      fetchMock.mockResolvedValueOnce(jsonResponse({}, 401));

      await bffFetch("/api/pacientes");

      expect(endSessionMock).toHaveBeenCalledTimes(1);
      expect(endSessionMock).toHaveBeenCalledWith({ preserveDrafts: true });
    });

    it("não encerra a sessão em 401 com redirectOnUnauthorized: false", async () => {
      fetchMock.mockResolvedValueOnce(jsonResponse({}, 401));

      await bffFetch("/api/login", { redirectOnUnauthorized: false });

      expect(endSessionMock).toHaveBeenCalledTimes(0);
    });

    it.each([403, 500])("não encerra a sessão em %i", async (status) => {
      fetchMock.mockResolvedValueOnce(jsonResponse({}, status));

      await bffFetch("/api/pacientes");

      expect(endSessionMock).toHaveBeenCalledTimes(0);
    });
  });

  describe("falhas da requisição", () => {
    it("repassa falha de rede como exceção", async () => {
      fetchMock.mockRejectedValueOnce(new TypeError("Failed to fetch"));

      await expect(bffFetch("/api/pacientes")).rejects.toThrow(
        "Failed to fetch",
      );
      expect(endSessionMock).not.toHaveBeenCalled();
    });

    it("repassa cancelamento da requisição como exceção", async () => {
      fetchMock.mockRejectedValueOnce(
        new DOMException("The operation was aborted.", "AbortError"),
      );

      await expect(bffFetch("/api/pacientes")).rejects.toMatchObject({
        name: "AbortError",
      });
    });
  });
});

describe("bffFetchJson", () => {
  it("devolve o JSON da resposta de sucesso", async () => {
    fetchMock.mockResolvedValueOnce(jsonResponse({ id: 1, nome: "Ana" }));

    await expect(bffFetchJson("/api/pacientes/1")).resolves.toEqual({
      id: 1,
      nome: "Ana",
    });
  });

  it("lança exceção com a mensagem da API, status e data", async () => {
    const body = { message: "Paciente não encontrado", code: "NOT_FOUND" };
    fetchMock.mockResolvedValueOnce(jsonResponse(body, 404));

    const error = await captureError(bffFetchJson("/api/pacientes/99"));

    expect(error).toBeInstanceOf(Error);
    expect(error.message).toBe("Paciente não encontrado");
    expect(error.status).toBe(404);
    expect(error.data).toEqual(body);
  });

  it("usa HTTP error <status> quando o JSON de erro não tem mensagem", async () => {
    const body = { detail: "campo inválido" };
    fetchMock.mockResolvedValueOnce(jsonResponse(body, 400));

    const error = await captureError(bffFetchJson("/api/pacientes"));

    expect(error.message).toBe("HTTP error 400");
    expect(error.status).toBe(400);
    expect(error.data).toEqual(body);
  });

  it("usa HTTP error <status> quando a resposta de erro não é JSON válido", async () => {
    fetchMock.mockResolvedValueOnce(
      new Response("<html>Erro interno</html>", { status: 500 }),
    );

    const error = await captureError(bffFetchJson("/api/pacientes"));

    expect(error.message).toBe("HTTP error 500");
    expect(error.status).toBe(500);
    expect(error.data).toEqual({});
  });

  it("em 401 encerra a sessão e lança exceção com status 401", async () => {
    fetchMock.mockResolvedValueOnce(
      jsonResponse({ message: "Token inválido" }, 401),
    );

    const error = await captureError(bffFetchJson("/api/pacientes"));

    expect(endSessionMock).toHaveBeenCalledTimes(1);
    expect(error.status).toBe(401);
    expect(error.message).toBe("Token inválido");
  });

  it("repassa falha de rede como exceção", async () => {
    fetchMock.mockRejectedValueOnce(new TypeError("Failed to fetch"));

    await expect(bffFetchJson("/api/pacientes")).rejects.toThrow(
      "Failed to fetch",
    );
  });

  it("repassa cancelamento da requisição como exceção", async () => {
    fetchMock.mockRejectedValueOnce(
      new DOMException("The operation was aborted.", "AbortError"),
    );

    await expect(bffFetchJson("/api/pacientes")).rejects.toMatchObject({
      name: "AbortError",
    });
  });
});