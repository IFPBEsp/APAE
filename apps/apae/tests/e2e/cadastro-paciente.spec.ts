import { expect, test, type Page } from "@playwright/test";

import { buildPatientData, type PatientData } from "./fixtures/paciente";
import { cleanupPatient } from "./helpers/patient-cleanup";
import { DadosPessoaisPage } from "./pages/dados-pessoais.page";
import { EnderecoPage } from "./pages/endereco.page";
import { ParentescoPage } from "./pages/parentesco.page";
import { PerfilPage } from "./pages/perfil.page";
import { ResponsavelPage } from "./pages/responsavel.page";
import { SaudeSocialPage } from "./pages/saude-social.page";

const REGISTER_DRAFT_KEY = "apae_register_cache";
const SUCCESS_TOAST = "Membro cadastrado com sucesso!";

const EXPECTED_MULTIPART_PARTS = ["patient", "photo", "reports"];

let createdPatient: { name: string; cpf: string } | undefined;

test.afterEach(async ({ page }) => {
  if (!createdPatient) return;

  const patient = createdPatient;
  createdPatient = undefined;
  await cleanupPatient(page, patient);
});

async function recordRegisterMultipartParts(page: Page): Promise<void> {
  await page.addInitScript(() => {
    const originalFetch = window.fetch.bind(window);
    window.fetch = (input, init) => {
      const url = input instanceof Request ? input.url : String(input);
      const method = (init?.method ?? (input instanceof Request ? input.method : "GET")).toUpperCase();
      if (
        method === "POST" &&
        /\/api\/patients\/?$/.test(new URL(url, location.href).pathname) &&
        init?.body instanceof FormData
      ) {
        (window as unknown as { __e2eRegisterParts?: string[] }).__e2eRegisterParts = [
          ...new Set(init.body.keys()),
        ];
      }
      return originalFetch(input, init);
    };
  });
}

async function registerMultipartParts(page: Page): Promise<string[]> {
  return page.evaluate(
    () => (window as unknown as { __e2eRegisterParts?: string[] }).__e2eRegisterParts ?? [],
  );
}

function cpfPattern(cpf: string): RegExp {
  return new RegExp(cpf.replace(/\D/g, "").split("").join("\\D?"));
}

test("CT-PAC-01 — cadastrar paciente completo", async ({ page }, testInfo) => {
  const baseURL = String(testInfo.project.use.baseURL ?? "http://localhost:3000/apae-geral");
  const appURL = (path: string) => new URL(path, `${baseURL}/`).toString();
  const patient: PatientData = buildPatientData();
  await recordRegisterMultipartParts(page);

  await test.step("Dados Pessoais", async () => {
    // Abre uma página da aplicação para ter acesso ao localStorage da origem
    // e começar o cadastro sem rascunho salvo.
    await page.goto(appURL(""));
    await page.evaluate((key) => localStorage.removeItem(key), REGISTER_DRAFT_KEY);
    await page.goto(appURL("patients/create"));

    const dadosPessoais = new DadosPessoaisPage(page);
    await dadosPessoais.expectLoaded();
    await dadosPessoais.fill(patient.personal);
    await dadosPessoais.next();
  });

  await test.step("Parentesco", async () => {
    const parentesco = new ParentescoPage(page);
    await parentesco.expectLoaded();
    await parentesco.fill(patient.kinship);
    await parentesco.next();

    await expect(page).toHaveURL(/\/patients\/create\/responsible$/);
  });

  await test.step("Responsável", async () => {
    const responsavel = new ResponsavelPage(page);
    await responsavel.expectLoaded();
    await responsavel.fill(patient.responsible);
    await responsavel.next();

    await expect(page).toHaveURL(/\/patients\/create\/address$/);
  });

  await test.step("Endereço", async () => {
    const endereco = new EnderecoPage(page);
    await endereco.expectLoaded();
    await endereco.fill(patient.address);
    await endereco.next();

    await expect(page).toHaveURL(/\/patients\/create\/additional$/);
  });

  await test.step("Saúde & Social", async () => {
    const saudeSocial = new SaudeSocialPage(page);
    await saudeSocial.expectLoaded();
    await saudeSocial.fill(patient.saudeSocial);
    await saudeSocial.next();

    await expect(page).toHaveURL(/\/patients\/create\/profile$/);
  });

  await test.step("Perfil", async () => {
    const perfil = new PerfilPage(page);
    await perfil.expectLoaded();
    await perfil.fill(patient.profile);

    await expect(perfil.submitButton).toBeEnabled();
  });

  await test.step("Envio", async () => {
    const perfil = new PerfilPage(page);
    const registerURL = appURL("api/patients");
    const registerResponse = page.waitForResponse(
      (response) =>
        response.request().method() === "POST" &&
        response.url().split("?")[0] === registerURL,
    );

    createdPatient = { name: patient.personal.name, cpf: patient.personal.cpf };
    await perfil.submit();

    const response = await registerResponse;
    expect(response.status()).toBe(201);

    expect(await response.request().headerValue("content-type")).toMatch(
      /^multipart\/form-data/,
    );
    expect(await registerMultipartParts(page)).toEqual(
      expect.arrayContaining(EXPECTED_MULTIPART_PARTS),
    );

    await expect(page.getByText(SUCCESS_TOAST)).toBeVisible();
    await expect(page).toHaveURL(/\/patients\/?(\?.*)?$/);

    await page.getByPlaceholder("Busque por nome").fill(patient.personal.name);
    await expect(
      page
        .locator("h3", { hasText: patient.personal.name })
        .locator("xpath=..")
        .getByText(cpfPattern(patient.personal.cpf)),
    ).toBeVisible();

    const draft = await page.evaluate(
      (key) => localStorage.getItem(key),
      REGISTER_DRAFT_KEY,
    );
    expect(draft).toBeNull();
  });
});
