import { SESSION_COOKIE_NAME } from "../../../src/lib/session-cookie";

export type BrowserCookie = {
  name: string;
  value: string;
};

export function extractSessionToken(cookies: BrowserCookie[]): string {
  const session = cookies.find((cookie) => cookie.name === SESSION_COOKIE_NAME);

  if (!session) {
    throw new Error("Cookie de sessão não encontrado para a limpeza E2E.");
  }

  try {
    const { accessToken } = JSON.parse(decodeURIComponent(session.value)) as {
      accessToken?: unknown;
    };

    if (typeof accessToken !== "string" || !accessToken) {
      throw new Error("accessToken ausente");
    }

    return accessToken;
  } catch {
    throw new Error("Não foi possível extrair o accessToken do cookie de sessão E2E.");
  }
}
