import { expect, type Locator, type Page } from "@playwright/test";

import type { AddressStepData, PatientAddressStepData } from "../fixtures/paciente";

export class EnderecoPage {
  readonly heading: Locator;
  readonly street: Locator;
  readonly number: Locator;
  readonly noNumber: Locator;
  readonly complement: Locator;
  readonly cep: Locator;
  readonly state: Locator;
  readonly city: Locator;
  readonly neighborhood: Locator;
  readonly proofOfAddress: Locator;
  readonly nextButton: Locator;

  constructor(private readonly page: Page) {
    this.heading = page.getByRole("heading", { name: "Endereço" });
    this.street = page.getByLabel("Rua *", { exact: true });
    this.number = page.getByTestId("patient-address-number");
    this.noNumber = page.getByRole("checkbox", { name: "Sem número?" });
    this.complement = page.getByLabel("Complemento", { exact: true });
    this.cep = page.getByLabel("CEP *", { exact: true });
    this.state = page.getByTestId("patient-address-state-select");
    this.city = page.getByLabel("Cidade *", { exact: true });
    this.neighborhood = page.getByLabel("Bairro *", { exact: true });
    this.proofOfAddress = page.getByLabel("Comprovante de Residência (opcional)", {
      exact: true,
    });
    this.nextButton = page.getByRole("button", { name: "Próximo" });
  }

  async expectLoaded(): Promise<void> {
    await expect(this.page).toHaveURL(/\/patients\/create\/address$/);
    await expect(this.heading).toBeVisible();
  }

  async fill(data: PatientAddressStepData): Promise<void> {
    await this.street.fill(data.street);

    if (data.noNumber) {
      await this.noNumber.check();
      await expect(this.number).toBeDisabled();
      await expect(this.number).toHaveValue("SN");
    } else {
      await this.number.fill(data.number);
    }

    if (data.complement) await this.complement.fill(data.complement);
    await this.cep.fill(data.cep);
    await this.state.click();
    await this.page.getByRole("option", { name: data.state, exact: true }).click();
    await expect(this.state).toHaveText(data.state);
    await this.city.fill(data.city);
    await this.neighborhood.fill(data.neighborhood);

    if (data.proofOfAddressPath) {
      await this.attachProofOfAddress(data.proofOfAddressPath);
    }
  }

  async attachProofOfAddress(path: string): Promise<void> {
    await this.proofOfAddress.setInputFiles(path);
    await expect(
      this.proofOfAddress.locator("xpath=..").getByText(/^Selecionado: /),
    ).toBeVisible();
  }

  async expectPrefilledWith(address: AddressStepData): Promise<void> {
    await expect(this.street).toHaveValue(address.street);
    await expect(this.cep).toHaveValue(address.cep);
    await expect(this.state).toHaveText(address.state);
    await expect(this.city).toHaveValue(address.city);
    await expect(this.neighborhood).toHaveValue(address.neighborhood);
    await expect(this.complement).toHaveValue(address.complement ?? "");

    if (address.noNumber) {
      await expect(this.noNumber).toBeChecked();
      await expect(this.number).toBeDisabled();
      await expect(this.number).toHaveValue("SN");
    } else {
      await expect(this.number).toHaveValue(address.number);
    }
  }

  async next(): Promise<void> {
    await this.nextButton.click();
  }
}
