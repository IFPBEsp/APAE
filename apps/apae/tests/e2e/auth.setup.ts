import { mkdirSync } from "node:fs";
import { dirname, resolve } from "node:path";

import { test } from "@playwright/test";

import { login } from "./helpers/login";

const storageStatePath = resolve(__dirname, ".auth/apae-geral.json");

test("autentica usuário E2E e salva o estado da sessão", async ({ page }, testInfo) => {
  const baseURL = String(testInfo.project.use.baseURL ?? "http://localhost:3000/apae-geral");

  await login(page, baseURL);

  mkdirSync(dirname(storageStatePath), { recursive: true });
  await page.context().storageState({ path: storageStatePath });
});
