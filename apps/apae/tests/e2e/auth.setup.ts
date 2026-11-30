import { mkdirSync } from "node:fs";
import { dirname, resolve } from "node:path";

import { expect, test } from "@playwright/test";

const storageStatePath = resolve(__dirname, ".auth/apae-geral.json");

test("autentica usuário E2E e salva o estado da sessão", async ({ page }) => {
  const username = process.env.E2E_USER;
  const password = process.env.E2E_PASSWORD;

  if (!username || !password) {
    throw new Error(
      "E2E_USER e E2E_PASSWORD são obrigatórios para executar o setup de autenticação.",
    );
  }

  await page.goto("/auth/login");
  await page.getByLabel("Usuário").fill(username);
  await page.getByLabel("Senha").fill(password);
  await page.getByRole("button", { name: "Entrar" }).click();

  await page.waitForURL(/\/apae-geral\/?$/);
  await expect(page).not.toHaveURL(/\/auth\/login/);

  mkdirSync(dirname(storageStatePath), { recursive: true });
  await page.context().storageState({ path: storageStatePath });
});
