import { expect, type Locator, type Page } from "@playwright/test";

import type { ResponsibleStepData } from "../fixtures/paciente";

/** Etapa Responsável: `/patients/create/responsible`. */
export class ResponsavelPage {
  readonly heading: Locator;
  readonly name: Locator;
  readonly contact: Locator;
  readonly kinship: Locator;
  readonly street: Locator;
  readonly number: Locator;
  readonly cep: Locator;
  readonly state: Locator;
  readonly city: Locator;
  readonly neighborhood: Locator;
  readonly nextButton: Locator;

  constructor(private readonly page: Page) {
    this.heading = page.getByRole("heading", { name: "Dados do Responsável" });
    this.name = page.getByLabel("Nome Completo *", { exact: true });
    this.contact = page.getByLabel("Contato de Emergência", { exact: true });
    this.kinship = page.getByLabel("Parentesco *", { exact: true });
    this.street = page.getByLabel("Rua *", { exact: true });
    this.number = page.getByLabel("Número *", { exact: true });
    this.cep = page.getByLabel("CEP *", { exact: true });
    this.state = page.getByRole("combobox", { name: "Estado *", exact: true });
    this.city = page.getByLabel("Cidade *", { exact: true });
    this.neighborhood = page.getByLabel("Bairro *", { exact: true });
    this.nextButton = page.getByRole("button", { name: "Próximo" });
  }

  async expectLoaded(): Promise<void> {
    await expect(this.page).toHaveURL(/\/patients\/create\/responsible$/);
    await expect(this.heading).toBeVisible();
  }

  async fill(data: ResponsibleStepData): Promise<void> {
    await this.name.fill(data.name);
    await this.contact.fill(data.contact);
    await this.kinship.fill(data.kinship);
    await this.street.fill(data.address.street);
    await this.number.fill(data.address.number);
    await this.cep.fill(data.address.cep);
    await this.state.click();
    await this.page.getByRole("option", { name: data.address.state, exact: true }).click();
    await this.city.fill(data.address.city);
    await this.neighborhood.fill(data.address.neighborhood);

    if (data.address.complement) {
      await this.page.getByLabel("Complemento", { exact: true }).fill(data.address.complement);
    }
  }

  async next(): Promise<void> {
    await this.nextButton.click();
  }
}
