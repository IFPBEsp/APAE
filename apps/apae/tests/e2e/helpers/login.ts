import { expect, type Page } from "@playwright/test";

export type LoginCredentials = {
  username: string;
  password: string;
};

export function getE2ECredentials(): LoginCredentials {
  return {
    username: process.env.E2E_USER ?? "admin@teste.local",
    password: process.env.E2E_PASSWORD ?? "123456",
  };
}

export async function login(page: Page, baseURL: string): Promise<void> {
  const loginURL = new URL("auth/login", `${baseURL}/`).toString();
  const { username, password } = getE2ECredentials();

  await page.goto(loginURL);
  await page.getByPlaceholder("Digite seu email ou CPF").fill(username);
  await page.getByPlaceholder("Digite sua senha").fill(password);
  await page.getByRole("button", { name: "Entrar" }).click();

  await page.waitForURL(/\/apae-geral\/?$/);
  await expect(page).not.toHaveURL(/\/auth\/login/);
}

export async function getSessionToken(page: Page): Promise<string> {
  const session = (await page.context().cookies()).find(
    (cookie) => cookie.name === "session",
  );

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
