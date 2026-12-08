import { describe, expect, it } from "vitest";
import { extractSessionToken } from "../../tests/e2e/helpers/session-token";
import { SESSION_COOKIE_NAME, SESSION_COOKIE_PATH } from "./session-cookie";

const sessionValue = encodeURIComponent(JSON.stringify({ accessToken: "token-geral" }));

describe("cookie de sessão isolado do APAE Geral", () => {
  it("usa nome e path próprios do produto", () => {
    expect(SESSION_COOKIE_NAME).toBe("apae_geral_session");
    expect(SESSION_COOKIE_PATH).toBe("/apae-geral");
  });

  it("o helper E2E lê o token do cookie apae_geral_session", () => {
    expect(
      extractSessionToken([
        { name: "session", value: encodeURIComponent(JSON.stringify({ accessToken: "outro" })) },
        { name: SESSION_COOKIE_NAME, value: sessionValue },
      ]),
    ).toBe("token-geral");
  });

  it("o helper E2E ignora o cookie legado session", () => {
    expect(() => extractSessionToken([{ name: "session", value: sessionValue }])).toThrow(
      "Cookie de sessão não encontrado",
    );
  });
});
