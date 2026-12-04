import { expect, type Locator, type Page } from "@playwright/test";

import type { ProfileStepData } from "../fixtures/paciente";

/** Etapa Perfil & Documentos: `/patients/create/profile`. */
export class PerfilPage {
  readonly heading: Locator;
  readonly photoInput: Locator;
  readonly patientCheckbox: Locator;
  readonly submitButton: Locator;

  constructor(private readonly page: Page) {
    this.heading = page.getByRole("heading", { name: "Informações Importantes" });
    this.photoInput = page.getByTestId("patient-profile-photo-input");
    this.patientCheckbox = page.getByRole("checkbox", { name: "Paciente" });
    this.submitButton = page.getByRole("button", { name: "Salvar", exact: true });
  }

  async expectLoaded(): Promise<void> {
    await expect(this.page).toHaveURL(/\/patients\/create\/profile$/);
    await expect(this.heading).toBeVisible();
  }

  async fill(data: ProfileStepData): Promise<void> {
    await this.photoInput.setInputFiles(data.photoPath);

    if (data.role === "Paciente") {
      await this.patientCheckbox.check();
    } else {
      await this.patientCheckbox.uncheck();
    }
  }

  /** Será acionado na Parte 5 do épico (envio do cadastro). */
  async submit(): Promise<void> {
    await this.submitButton.click();
  }
}
