import { mkdirSync } from "node:fs";
import { dirname, resolve } from "node:path";

import { expect, test } from "@playwright/test";

const storageStatePath = resolve(__dirname, ".auth/apae-geral.json");

test("autentica usuário E2E e salva o estado da sessão", async ({ page }, testInfo) => {
  const username = process.env.E2E_USER ?? "admin@teste.local";
  const password = process.env.E2E_PASSWORD ?? "123456";
  const baseURL = String(testInfo.project.use.baseURL ?? "http://localhost:3000/apae-geral");
  const loginURL = new URL("auth/login", `${baseURL}/`).toString();

  await page.goto(loginURL);
  await page.getByPlaceholder("Digite seu email ou CPF").fill(username);
  await page.getByPlaceholder("Digite sua senha").fill(password);
  await page.getByRole("button", { name: "Entrar" }).click();

  await page.waitForURL(/\/apae-geral\/?$/);
  await expect(page).not.toHaveURL(/\/auth\/login/);

  mkdirSync(dirname(storageStatePath), { recursive: true });
  await page.context().storageState({ path: storageStatePath });
});
