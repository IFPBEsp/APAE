import { expect, type Locator, type Page } from "@playwright/test";

import type { ResponsibleStepData } from "../fixtures/paciente";

export class ResponsavelPage {
  readonly heading: Locator;
  readonly name: Locator;
  readonly contact: Locator;
  readonly kinship: Locator;
  readonly street: Locator;
  readonly number: Locator;
  readonly noNumber: Locator;
  readonly complement: Locator;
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
    this.noNumber = page.getByRole("checkbox", { name: "Sem número?" });
    this.complement = page.getByLabel("Complemento", { exact: true });
    this.cep = page.getByLabel("CEP *", { exact: true });
    this.state = page.getByTestId("guardian-state-select");
    this.city = page.getByLabel("Cidade *", { exact: true });
    this.neighborhood = page.getByLabel("Bairro *", { exact: true });
    this.nextButton = page.getByRole("button", { name: "Próximo" });
  }

  async expectLoaded(): Promise<void> {
    await expect(this.page).toHaveURL(/\/patients\/create\/responsible$/);
    await expect(this.heading).toBeVisible();
  }

  async expectPrefilledFromKinship(name: string, kinship: string): Promise<void> {
    await expect(this.name).toHaveValue(name);
    await expect(this.kinship).toHaveValue(kinship);
  }

  async fill(data: ResponsibleStepData): Promise<void> {
    const { address } = data;

    await this.name.fill(data.name);
    if (data.contact) await this.contact.fill(data.contact);
    await this.kinship.fill(data.kinship);
    await this.street.fill(address.street);

    if (address.noNumber) {
      await this.noNumber.check();
      await expect(this.number).toBeDisabled();
      await expect(this.number).toHaveValue("SN");
    } else {
      await this.number.fill(address.number);
    }

    if (address.complement) await this.complement.fill(address.complement);
    await this.cep.fill(address.cep);
    await this.state.click();
    await this.page.getByRole("option", { name: address.state, exact: true }).click();
    await expect(this.state).toHaveText(address.state);
    await this.city.fill(address.city);
    await this.neighborhood.fill(address.neighborhood);
  }

  async next(): Promise<void> {
    await this.nextButton.click();
  }
}
