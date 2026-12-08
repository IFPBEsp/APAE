import { beforeEach, describe, expect, it, vi } from "vitest";
import { AxiosError } from "axios";

const { getMock } = vi.hoisted(() => ({ getMock: vi.fn() }));

vi.mock("@/lib/axios", () => ({
  createBaseApi: vi.fn(async () => ({ get: getMock })),
}));

import { GET } from "./route";

describe("GET /api/appointments/counts (BFF)", () => {
  beforeEach(() => {
    getMock.mockReset();
  });

  it("repassa a requisição ao backend e devolve 200 com o JSON de contagens", async () => {
    const counts = { total: 150, active: 120, inactive: 30 };
    getMock.mockResolvedValue({ data: counts });

    const res = await GET();

    expect(getMock).toHaveBeenCalledWith("/appointments/counts");
    expect(res.status).toBe(200);
    expect(await res.json()).toEqual(counts);
  });

  it("propaga status e mensagem quando o backend falha com AxiosError", async () => {
    getMock.mockRejectedValue(
      new AxiosError("fail", "ERR_BAD_REQUEST", undefined, undefined, {
        status: 403,
        data: { message: "Acesso negado" },
      } as never),
    );

    const res = await GET();

    expect(res.status).toBe(403);
    expect(await res.json()).toEqual({ message: "Acesso negado" });
  });

  it("retorna mensagem padrão em AxiosError sem message e 500 em erro genérico", async () => {
    getMock.mockRejectedValueOnce(
      new AxiosError("fail", "ERR_BAD_RESPONSE", undefined, undefined, {
        status: 502,
        data: {},
      } as never),
    );

    const axiosRes = await GET();
    expect(axiosRes.status).toBe(502);
    expect(await axiosRes.json()).toEqual({
      message: "Erro ao buscar totais de agendamentos",
    });

    getMock.mockRejectedValueOnce(new Error("unexpected"));

    const genericRes = await GET();
    expect(genericRes.status).toBe(500);
    expect(await genericRes.json()).toEqual({
      message: "Erro interno do servidor",
    });
  });
});
