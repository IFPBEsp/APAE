import { expect, type Locator, type Page } from "@playwright/test";

import type { ProfileStepData } from "../fixtures/paciente";

export class PerfilPage {
  readonly heading: Locator;
  readonly photoInput: Locator;
  readonly patientCheckbox: Locator;
  readonly studentCheckbox: Locator;
  readonly submitButton: Locator;

  constructor(private readonly page: Page) {
    this.heading = page.getByRole("heading", { name: "Informações Importantes" });
    this.photoInput = page.getByTestId("patient-profile-photo-input");
    this.patientCheckbox = page.getByRole("checkbox", { name: "Paciente", exact: true });
    this.studentCheckbox = page.getByRole("checkbox", { name: "Aluno", exact: true });
    this.submitButton = page.getByRole("button", { name: "Salvar", exact: true });
  }

  async expectLoaded(): Promise<void> {
    await expect(this.page).toHaveURL(/\/patients\/create\/profile$/);
    await expect(this.heading).toBeVisible();
  }

  async fill(data: ProfileStepData): Promise<void> {
    if (data.photoPath) {
      await this.photoInput.setInputFiles(data.photoPath);
    }

    await this.patientCheckbox.setChecked(data.isPatient);
    await this.studentCheckbox.setChecked(data.isStudent);
  }

  async submit(): Promise<void> {
    await this.submitButton.click();
  }
}
