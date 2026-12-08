import { expect, test, type Page } from "@playwright/test";

import {
  buildPatientData,
  buildResidesWithGuardianPatientData,
  type PatientData,
} from "./fixtures/paciente";
import { cleanupPatient } from "./helpers/patient-cleanup";
import { DadosPessoaisPage } from "./pages/dados-pessoais.page";
import { EnderecoPage } from "./pages/endereco.page";
import { ParentescoPage } from "./pages/parentesco.page";
import { PerfilPage } from "./pages/perfil.page";
import { ResponsavelPage } from "./pages/responsavel.page";
import { SaudeSocialPage } from "./pages/saude-social.page";

const REGISTER_DRAFT_KEY = "apae_register_cache";
const SUCCESS_TOAST = "Membro cadastrado com sucesso!";

type RegisterPatientPayload = Record<string, unknown> & {
  address: Record<string, unknown>;
  guardian: Record<string, unknown> & { address: Record<string, unknown> };
  parents: Record<string, unknown>[];
  annualRegistry: Record<string, unknown>;
};

type RegisterCapture = {
  parts?: string[];
  patient?: RegisterPatientPayload;
};

let createdPatient: { name: string; cpf: string } | undefined;

test.afterEach(async ({ page }) => {
  if (!createdPatient) return;

  const patient = createdPatient;
  createdPatient = undefined;
  await cleanupPatient(page, patient);
});

async function recordRegisterRequest(page: Page): Promise<void> {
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
        const capture: RegisterCapture = { parts: [...new Set(init.body.keys())] };
        (window as unknown as { __e2eRegister?: RegisterCapture }).__e2eRegister = capture;

        const patientPart = init.body.get("patient");
        if (patientPart instanceof Blob) {
          void patientPart.text().then((text) => {
            capture.patient = JSON.parse(text) as RegisterPatientPayload;
          });
        }
      }
      return originalFetch(input, init);
    };
  });
}

async function registerRequest(page: Page): Promise<Required<RegisterCapture>> {
  await page.waitForFunction(
    () => (window as unknown as { __e2eRegister?: RegisterCapture }).__e2eRegister?.patient,
  );
  return page.evaluate(
    () =>
      (window as unknown as { __e2eRegister: Required<RegisterCapture> }).__e2eRegister,
  );
}

function cpfPattern(cpf: string): RegExp {
  return new RegExp(cpf.replace(/\D/g, "").split("").join("\\D?"));
}

function isoDate(date: string): string {
  const [day, month, year] = date.split("/");
  return `${year}-${month}-${day}`;
}

function appURLFor(baseURL: string) {
  return (path: string) => new URL(path, `${baseURL}/`).toString();
}

async function fillRegistration(
  page: Page,
  appURL: (path: string) => string,
  patient: PatientData,
  options: {
    kinships?: (parentesco: ParentescoPage) => Promise<void>;
    address?: (endereco: EnderecoPage) => Promise<void>;
  } = {},
): Promise<void> {
  await test.step("Dados Pessoais", async () => {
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
    await (options.kinships
      ? options.kinships(parentesco)
      : parentesco.fill(patient.kinships));
    await parentesco.next();

    await expect(page).toHaveURL(/\/patients\/create\/responsible$/);
  });

  await test.step("Responsável", async () => {
    const responsavel = new ResponsavelPage(page);
    await responsavel.expectLoaded();

    const legalGuardian = patient.kinships.find((kinship) => kinship.isLegalGuardian);
    if (legalGuardian) {
      await responsavel.expectPrefilledFromKinship(legalGuardian.name, legalGuardian.type);
    }

    await responsavel.fill(patient.responsible);
    await responsavel.next();

    await expect(page).toHaveURL(/\/patients\/create\/address$/);
  });

  await test.step("Endereço", async () => {
    const endereco = new EnderecoPage(page);
    await endereco.expectLoaded();
    if (options.address) {
      await options.address(endereco);
    } else if (patient.address) {
      await endereco.fill(patient.address);
    }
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
}

async function submitRegistration(
  page: Page,
  appURL: (path: string) => string,
  patient: PatientData,
): Promise<Required<RegisterCapture>> {
  return test.step("Envio", async () => {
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
    const request = await registerRequest(page);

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

    return request;
  });
}

test("CT-PAC-01 — cadastrar paciente completo", async ({ page }, testInfo) => {
  const appURL = appURLFor(String(testInfo.project.use.baseURL ?? "http://localhost:3000/apae-geral"));
  const patient = buildPatientData();
  const { personal, responsible, saudeSocial } = patient;
  const address = patient.address!;
  const [guardianKinship, deceasedKinship] = patient.kinships;
  await recordRegisterRequest(page);

  await fillRegistration(page, appURL, patient, {
    kinships: async (parentesco) => {
      await parentesco.fill(patient.kinships);

      const extra = await parentesco.addKinship();
      await parentesco.name(extra).fill("Parente Removido");
      await parentesco.removeKinship(extra);

      await expect(parentesco.names).toHaveCount(patient.kinships.length);
      await expect(parentesco.name(0)).toHaveValue(guardianKinship.name);
      await expect(parentesco.name(1)).toHaveValue(deceasedKinship.name);
      await expect(parentesco.legalGuardian(0)).toBeChecked();
    },
  });

  const request = await submitRegistration(page, appURL, patient);

  await test.step("Conteúdo enviado", async () => {
    expect(request.parts).toEqual(
      expect.arrayContaining([
        "patient",
        "photo",
        "reports",
        "cpf",
        "rg",
        "birth_certificate",
        "proof_of_address",
      ]),
    );

    expect(request.patient).toMatchObject({
      fullName: personal.name,
      cpf: personal.cpf.replace(/^(\d{3})(\d{3})(\d{3})(\d{2})$/, "$1.$2.$3-$4"),
      cns: personal.cns,
      nis: personal.nis,
      rg: personal.rg!.number,
      issuingAgency: personal.rg!.issuingBody,
      issueDate: isoDate(personal.rg!.issuingDate),
      birthDate: isoDate(personal.birthDate),
      nationality: personal.birthPlace,
      contact: personal.phone,
      registryOffice: null,
      book: null,
      fls: null,
      allergies: saudeSocial.allergies,
      continuousMedication: saudeSocial.medications,
      isPatient: true,
      isStudent: true,
      address: {
        street: address.street,
        number: "SN",
        complement: address.complement,
        cep: address.cep,
        state: address.state,
        city: address.city,
        neighborhood: address.neighborhood,
      },
      guardian: {
        name: responsible.name,
        contact: responsible.contact,
        kinship: responsible.kinship,
        address: {
          street: responsible.address.street,
          number: responsible.address.number,
          complement: responsible.address.complement,
          cep: responsible.address.cep,
          state: responsible.address.state,
          city: responsible.address.city,
          neighborhood: responsible.address.neighborhood,
        },
      },
      annualRegistry: {
        bpc: true,
        diseases: saudeSocial.diseases,
        continuousMedication: saudeSocial.medications,
        familyIncome: 2100,
      },
    });
    expect(String(request.patient.birthCertificateNumber).replace(/\D/g, "")).toBe(
      personal.birthCertificate,
    );

    expect(request.patient.parents).toHaveLength(2);
    expect(request.patient.parents).toEqual([
      expect.objectContaining({
        name: guardianKinship.name,
        rg: guardianKinship.rg,
        profession: guardianKinship.occupation,
        kinship: guardianKinship.type,
        isAlive: true,
      }),
      expect.objectContaining({
        name: deceasedKinship.name,
        rg: deceasedKinship.rg,
        profession: deceasedKinship.occupation,
        kinship: deceasedKinship.type,
        isAlive: false,
      }),
    ]);
  });
});

test("CT-PAC-02 — cadastrar aluno cujo responsável reside com ele", async ({ page }, testInfo) => {
  const appURL = appURLFor(String(testInfo.project.use.baseURL ?? "http://localhost:3000/apae-geral"));
  const patient = buildResidesWithGuardianPatientData();
  const guardianAddress = patient.responsible.address;
  await recordRegisterRequest(page);

  await fillRegistration(page, appURL, patient, {
    address: async (endereco) => {
      await endereco.expectPrefilledWith(guardianAddress);
    },
  });

  const request = await submitRegistration(page, appURL, patient);

  await test.step("Conteúdo enviado", async () => {
    expect([...request.parts].sort()).toEqual(["patient", "reports"]);

    expect(request.patient).toMatchObject({
      isPatient: false,
      isStudent: true,
      rg: null,
      issuingAgency: null,
      issueDate: null,
      contact: null,
      registryOffice: patient.personal.registryOffice,
      book: patient.personal.book,
      fls: patient.personal.sheet,
      annualRegistry: { bpc: false, familyIncome: null },
      guardian: {
        contact: null,
        address: { number: "SN", street: guardianAddress.street },
      },
      address: {
        number: "SN",
        street: guardianAddress.street,
        cep: guardianAddress.cep,
        city: guardianAddress.city,
        neighborhood: guardianAddress.neighborhood,
        state: guardianAddress.state,
      },
    });
    expect(request.patient.parents).toEqual([
      expect.objectContaining({ rg: null, cpf: null, profession: null, isAlive: true }),
    ]);
  });
});
