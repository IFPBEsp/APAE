import { expect, type Locator, type Page } from "@playwright/test";

import type { SaudeSocialStepData } from "../fixtures/paciente";

export class SaudeSocialPage {
  readonly heading: Locator;
  readonly diseases: Locator;
  readonly vaccines: Locator;
  readonly medications: Locator;
  readonly allergies: Locator;
  readonly disabilityTypes: Locator;
  readonly reportInput: Locator;
  readonly careTypes: Locator;
  readonly householdIncome: Locator;
  readonly bpcYes: Locator;
  readonly bpcNo: Locator;
  readonly nextButton: Locator;

  constructor(private readonly page: Page) {
    this.heading = page.getByRole("heading", { name: "Informações Adicionais" });
    this.diseases = page.getByLabel("Doenças (atuais e anteriores)", {
      exact: true,
    });
    this.vaccines = page.getByRole("combobox", {
      name: /Selecione as vacinas/,
    });
    this.medications = page.getByLabel("Medicação", { exact: true });
    this.allergies = page.getByLabel("Tem alergias? Quais?", { exact: true });
    this.disabilityTypes = page.getByRole("combobox", {
      name: /Selecione as deficiências/,
    });
    this.reportInput = page.getByTestId("patient-additional-report-input");
    this.careTypes = page.getByRole("combobox", {
      name: /Selecione os atendimentos necessários/,
    });
    this.householdIncome = page.getByLabel("Renda Familiar:", { exact: true });
    this.bpcYes = page.getByRole("checkbox", { name: "Sim", exact: true });
    this.bpcNo = page.getByRole("checkbox", { name: "Não", exact: true });
    this.nextButton = page.getByRole("button", { name: "Próximo" });
  }

  async expectLoaded(): Promise<void> {
    await expect(this.page).toHaveURL(/\/patients\/create\/additional$/);
    await expect(this.heading).toBeVisible();
  }

  private async selectFirstOption(trigger: Locator): Promise<void> {
    await trigger.click();
    const firstOption = this.page.getByRole("option").first();
    await expect(firstOption).toBeVisible();
    await firstOption.click();
    await this.page.keyboard.press("Escape");
  }

  async fill(data: SaudeSocialStepData): Promise<void> {
    if (data.diseases) await this.diseases.fill(data.diseases);
    await this.selectFirstOption(this.vaccines);
    if (data.medications) await this.medications.fill(data.medications);
    if (data.allergies) await this.allergies.fill(data.allergies);
    await this.selectFirstOption(this.disabilityTypes);
    await this.reportInput.setInputFiles(data.reportPath);
    await expect(
      this.reportInput.locator("xpath=..").getByText(/^Selecionado: /),
    ).toBeVisible();
    await this.selectFirstOption(this.careTypes);

    if (data.householdIncome) {
      await this.householdIncome.fill(data.householdIncome);
      await expect(this.householdIncome).toHaveValue(
        new RegExp(`${data.householdIncome.replace(/\./g, "\\.")}$`),
      );
    }

    const bpc = data.bpc === "Sim" ? this.bpcYes : this.bpcNo;
    await bpc.click();
    await expect(bpc).toBeChecked();
    await expect(data.bpc === "Sim" ? this.bpcNo : this.bpcYes).not.toBeChecked();
  }

  async next(): Promise<void> {
    await this.nextButton.click();
  }
}
