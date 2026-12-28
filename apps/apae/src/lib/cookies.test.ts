import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { cookies } from "next/headers";
import { getTokenFromCookie, removeSessionCookie, setSessionCookie } from "./cookies";

vi.mock("next/headers", () => ({ cookies: vi.fn() }));

const store = {
  get: vi.fn(),
  set: vi.fn(),
};

beforeEach(() => {
  vi.resetAllMocks();
  vi.stubEnv("NODE_ENV", "production");
  vi.mocked(cookies).mockResolvedValue(store as unknown as Awaited<ReturnType<typeof cookies>>);
});

afterEach(() => vi.unstubAllEnvs());

describe("cookie de sessão do APAE Geral", () => {
  const attributes = {
    path: "/apae-geral",
    httpOnly: true,
    secure: true,
    sameSite: "lax",
  };

  it("emite e expira o mesmo cookie com o escopo do produto", async () => {
    const payload = { accessToken: "test-token" };

    await setSessionCookie(payload);
    await removeSessionCookie();

    expect(store.set).toHaveBeenNthCalledWith(1, "apae_geral_session", JSON.stringify(payload), attributes);
    expect(store.set).toHaveBeenNthCalledWith(2, "apae_geral_session", "", { ...attributes, maxAge: 0 });
  });

  it("lê a sessão pelo nome específico do produto", async () => {
    store.get.mockReturnValue({ value: JSON.stringify({ accessToken: "test-token" }) });

    expect(await getTokenFromCookie()).toBe("test-token");
    expect(store.get).toHaveBeenCalledWith("apae_geral_session");
  });
});
