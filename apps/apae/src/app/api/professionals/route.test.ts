import { describe, it, expect, vi, beforeEach } from "vitest";
import { AxiosError } from "axios";

const { getMock } = vi.hoisted(() => ({ getMock: vi.fn() }));

vi.mock("@/lib/axios", () => ({
  createBaseApi: vi.fn(async () => ({ get: getMock })),
}));

import { GET } from "./route";

function makeRequest(query = "") {
  return new Request(`http://localhost/apae-geral/api/professionals${query}`);
}

function sentToBackend() {
  const url = getMock.mock.calls[0][0] as string;
  const [path, queryString = ""] = url.split("?");
  return { path, params: new URLSearchParams(queryString) };
}

describe("GET /api/professionals (BFF)", () => {
  beforeEach(() => {
    getMock.mockReset();
    getMock.mockResolvedValue({ data: { content: [] } });
  });

  it("repassa page e size ao backend", async () => {
    await GET(makeRequest("?page=1&size=5"));

    const { path, params } = sentToBackend();
    expect(path).toBe("/professionals");
    expect(params.get("page")).toBe("1");
    expect(params.get("size")).toBe("5");
  });

  it("repassa o parâmetro ativo", async () => {
    await GET(makeRequest("?ativo=true"));

    expect(sentToBackend().params.get("ativo")).toBe("true");
  });

  it("repassa page, size e ativo juntos", async () => {
    await GET(makeRequest("?ativo=false&page=2&size=100"));

    const { params } = sentToBackend();
    expect(params.get("ativo")).toBe("false");
    expect(params.get("page")).toBe("2");
    expect(params.get("size")).toBe("100");
  });

  it("repassa sort, inclusive quando repetido", async () => {
    await GET(makeRequest("?sort=name,asc&sort=id,desc"));

    expect(sentToBackend().params.getAll("sort")).toEqual([
      "name,asc",
      "id,desc",
    ]);
  });

  it("não envia query string quando nenhum parâmetro é informado", async () => {
    await GET(makeRequest());

    expect(getMock).toHaveBeenCalledWith("/professionals");
  });

  it("não repassa parâmetros desconhecidos", async () => {
    await GET(makeRequest("?page=0&foo=bar"));

    const { params } = sentToBackend();
    expect(params.get("page")).toBe("0");
    expect(params.has("foo")).toBe(false);
  });

  it("devolve 200 com o corpo do backend", async () => {
    getMock.mockResolvedValue({ data: { content: [{ id: "1" }] } });

    const res = await GET(makeRequest("?page=0&size=10"));

    expect(res.status).toBe(200);
    expect(await res.json()).toEqual({ content: [{ id: "1" }] });
  });

  it("propaga status e mensagem quando o backend falha", async () => {
    getMock.mockRejectedValue(
      new AxiosError("fail", "ERR_BAD_REQUEST", undefined, undefined, {
        status: 400,
        data: { message: "size inválido" },
      } as never),
    );

    const res = await GET(makeRequest("?size=abc"));

    expect(res.status).toBe(400);
    expect(await res.json()).toEqual({ message: "size inválido" });
  });
});
