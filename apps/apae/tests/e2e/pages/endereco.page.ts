import { expect, type Locator, type Page } from "@playwright/test";

import type { AddressStepData } from "../fixtures/paciente";

/** Etapa Endereço: `/patients/create/address`. */
export class EnderecoPage {
  readonly heading: Locator;
  readonly street: Locator;
  readonly number: Locator;
  readonly cep: Locator;
  readonly state: Locator;
  readonly city: Locator;
  readonly neighborhood: Locator;
  readonly nextButton: Locator;

  constructor(private readonly page: Page) {
    this.heading = page.getByRole("heading", { name: "Endereço" });
    this.street = page.getByLabel("Rua *", { exact: true });
    this.number = page.getByTestId("patient-address-number");
    this.cep = page.getByLabel("CEP *", { exact: true });
    this.state = page.getByRole("combobox", { name: "Estado *", exact: true });
    this.city = page.getByLabel("Cidade *", { exact: true });
    this.neighborhood = page.getByLabel("Bairro *", { exact: true });
    this.nextButton = page.getByRole("button", { name: "Próximo" });
  }

  async expectLoaded(): Promise<void> {
    await expect(this.page).toHaveURL(/\/patients\/create\/address$/);
    await expect(this.heading).toBeVisible();
  }

  async fill(data: AddressStepData): Promise<void> {
    await this.street.fill(data.street);
    await this.number.fill(data.number);
    await this.cep.fill(data.cep);
    await this.state.click();
    await this.page.getByRole("option", { name: data.state, exact: true }).click();
    await this.city.fill(data.city);
    await this.neighborhood.fill(data.neighborhood);

    if (data.complement) {
      await this.page.getByLabel("Complemento", { exact: true }).fill(data.complement);
    }
  }

  async next(): Promise<void> {
    await this.nextButton.click();
  }
}
