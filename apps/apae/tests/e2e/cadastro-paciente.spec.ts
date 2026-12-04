import { expect, test } from "@playwright/test";

import { buildPatientData } from "./fixtures/paciente";
import { DadosPessoaisPage } from "./pages/dados-pessoais.page";
import { EnderecoPage } from "./pages/endereco.page";
import { ParentescoPage } from "./pages/parentesco.page";
import { PerfilPage } from "./pages/perfil.page";
import { ResponsavelPage } from "./pages/responsavel.page";
import { SaudeSocialPage } from "./pages/saude-social.page";

const REGISTER_DRAFT_KEY = "apae_register_cache";

test("CT-PAC-01 — cadastrar paciente completo", async ({ page }, testInfo) => {
  const baseURL = String(testInfo.project.use.baseURL ?? "http://localhost:3000/apae-geral");
  const appURL = (path: string) => new URL(path, `${baseURL}/`).toString();
  const patient = buildPatientData();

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
});
