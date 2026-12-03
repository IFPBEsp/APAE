import { expect, type Locator, type Page } from "@playwright/test";

import type { PersonalStepData } from "../fixtures/paciente";

/** Etapa Dados Pessoais: `/patients/create/personal`. */
export class DadosPessoaisPage {
  readonly heading: Locator;
  readonly name: Locator;
  readonly cpf: Locator;
  readonly cns: Locator;
  readonly birthCertificate: Locator;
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
    this.cns = page.getByLabel("CNS *", { exact: true });
    this.birthCertificate = page.getByLabel("Certidão de Nascimento *", { exact: true });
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

  async fill(data: PersonalStepData): Promise<void> {
    await this.name.fill(data.name);
    await this.cpf.fill(data.cpf);
    await this.cns.fill(data.cns);
    await this.birthCertificate.fill(data.birthCertificate);

    // Certidão com menos de 32 dígitos é do modelo antigo e exige cartório, livro e folha.
    if (data.birthCertificate.replace(/\D/g, "").length < 32) {
      await this.registryOffice.fill(data.registryOffice);
      await this.book.fill(data.book);
      await this.sheet.fill(data.sheet);
    }

    // O campo usa máscara (@react-input/mask); confere que o valor ficou no formato esperado.
    await this.birthDate.fill(data.birthDate);
    await expect(this.birthDate).toHaveValue(data.birthDate);

    await this.birthPlace.fill(data.birthPlace);
    await this.phone.fill(data.phone);
  }

  async next(): Promise<void> {
    await this.nextButton.click();
  }
}
