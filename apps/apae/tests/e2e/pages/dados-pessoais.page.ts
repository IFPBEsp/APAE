import { expect, type Locator, type Page } from "@playwright/test";

import type { PersonalStepData } from "../fixtures/paciente";

const BIRTH_CERTIFICATE_REGISTRATION_DIGITS = 32;

export class DadosPessoaisPage {
  readonly heading: Locator;
  readonly name: Locator;
  readonly cpf: Locator;
  readonly cpfFile: Locator;
  readonly cns: Locator;
  readonly nis: Locator;
  readonly rg: Locator;
  readonly rgIssuingBody: Locator;
  readonly rgIssuingDate: Locator;
  readonly rgFile: Locator;
  readonly birthCertificate: Locator;
  readonly birthCertificateFile: Locator;
  readonly oldCertificateHint: Locator;
  readonly registryOffice: Locator;
  readonly book: Locator;
  readonly sheet: Locator;
  readonly birthDate: Locator;
  readonly birthPlace: Locator;
  readonly phone: Locator;
  readonly nextButton: Locator;

  constructor(private readonly page: Page) {
    this.heading = page.getByRole("heading", { name: "Dados Pessoais" });
    this.name = page.getByLabel("Nome Completo *", { exact: true });
    this.cpf = page.getByLabel("CPF *", { exact: true });
    this.cpfFile = page.getByLabel("Cópia do CPF (opcional)", { exact: true });
    this.cns = page.getByLabel("CNS *", { exact: true });
    this.nis = page.getByLabel("NIS", { exact: true });
    this.rg = page.getByLabel("RG", { exact: true });
    this.rgIssuingBody = page.getByLabel("Órgão Emissor", { exact: true });
    this.rgIssuingDate = page.getByLabel("Data de Emissão", { exact: true });
    this.rgFile = page.getByLabel("Cópia do RG (opcional)", { exact: true });
    this.birthCertificate = page.getByLabel("Certidão de Nascimento *", { exact: true });
    this.birthCertificateFile = page.getByLabel(
      "Cópia da Certidão de Nascimento (opcional)",
      { exact: true },
    );
    this.oldCertificateHint = page.getByText(
      "Certidão sem matrícula: informe cartório, livro e folha",
    );
    this.registryOffice = page.getByLabel("Cartório *", { exact: true });
    this.book = page.getByLabel("Livro *", { exact: true });
    this.sheet = page.getByLabel("Folha *", { exact: true });
    this.birthDate = page.getByLabel("Data de Nascimento *", { exact: true });
    this.birthPlace = page.getByLabel("Naturalidade *", { exact: true });
    this.phone = page.getByLabel("Telefone", { exact: true });
    this.nextButton = page.getByRole("button", { name: "Próximo" });
  }

  async expectLoaded(): Promise<void> {
    await expect(this.page).toHaveURL(/\/patients\/create\/personal$/);
    await expect(this.heading).toBeVisible();
  }

  private async attach(input: Locator, path: string): Promise<void> {
    await input.setInputFiles(path);
    await expect(
      input.locator("xpath=..").getByText(/^Selecionado: /),
    ).toBeVisible();
  }

  async fill(data: PersonalStepData): Promise<void> {
    await this.name.fill(data.name);
    await this.cpf.fill(data.cpf);
    await this.cns.fill(data.cns);

    if (data.nis) {
      await this.nis.fill(data.nis);
      await expect(this.nis).toHaveValue(data.nis);
    }

    if (data.rg) {
      await this.rg.fill(data.rg.number);
      await this.rgIssuingBody.fill(data.rg.issuingBody);
      await expect(this.rgIssuingBody).toHaveValue(data.rg.issuingBody);
      await this.rgIssuingDate.fill(data.rg.issuingDate);
      await expect(this.rgIssuingDate).toHaveValue(data.rg.issuingDate);
    }

    await this.birthCertificate.fill(data.birthCertificate);

    const certificateDigits = data.birthCertificate.replace(/\D/g, "").length;
    if (certificateDigits < BIRTH_CERTIFICATE_REGISTRATION_DIGITS) {
      await expect(this.oldCertificateHint).toBeVisible();
      await this.registryOffice.fill(data.registryOffice ?? "");
      await this.book.fill(data.book ?? "");
      await this.sheet.fill(data.sheet ?? "");
    } else {
      await expect(this.birthCertificate).toHaveValue(/^\d{6} \d{2} \d{2} \d{4} \d \d{5} \d{3} \d{7} \d{2}$/);
      await expect(this.oldCertificateHint).toBeHidden();
      await expect(this.registryOffice).toBeHidden();
      await expect(this.book).toBeHidden();
      await expect(this.sheet).toBeHidden();
    }

    await this.birthDate.fill(data.birthDate);
    await expect(this.birthDate).toHaveValue(data.birthDate);

    await this.birthPlace.fill(data.birthPlace);

    if (data.phone) {
      await this.phone.fill(data.phone);
    }

    const { cpfPath, rgPath, birthCertificatePath } = data.documents ?? {};
    if (cpfPath) await this.attach(this.cpfFile, cpfPath);
    if (rgPath) await this.attach(this.rgFile, rgPath);
    if (birthCertificatePath) {
      await this.attach(this.birthCertificateFile, birthCertificatePath);
    }
  }

  async next(): Promise<void> {
    await this.nextButton.click();
  }
}
