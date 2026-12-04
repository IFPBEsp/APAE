import { expect, type Locator, type Page } from "@playwright/test";

import type { KinshipStepData } from "../fixtures/paciente";

/** Etapa Parentesco: `/patients/create/kinships`. Preenche um único parente. */
export class ParentescoPage {
  readonly heading: Locator;
  readonly addKinshipButton: Locator;
  readonly name: Locator;
  readonly cpf: Locator;
  readonly occupation: Locator;
  readonly type: Locator;
  readonly aliveYes: Locator;
  readonly aliveNo: Locator;
  readonly legalGuardian: Locator;
  readonly nextButton: Locator;

  constructor(private readonly page: Page) {
    this.heading = page.getByRole("heading", { name: "Dados dos Parentes" });
    this.addKinshipButton = page.getByRole("button", { name: "Adicionar Parente" });
    this.name = page.getByLabel("Nome Completo *", { exact: true });
    this.cpf = page.getByLabel("CPF do parente *", { exact: true });
    this.occupation = page.getByLabel("Profissão?", { exact: true });
    this.type = page.getByLabel("Parentesco *", { exact: true });
    this.aliveYes = page.getByRole("checkbox", { name: "Sim", exact: true });
    this.aliveNo = page.getByRole("checkbox", { name: "Não", exact: true });
    this.legalGuardian = page.getByRole("checkbox", {
      name: "Este parente é o Responsável Legal do paciente?",
    });
    this.nextButton = page.getByRole("button", { name: "Próximo" });
  }

  async expectLoaded(): Promise<void> {
    await expect(this.page).toHaveURL(/\/patients\/create\/kinships$/);
    await expect(this.heading).toBeVisible();
  }

  async fill(data: KinshipStepData): Promise<void> {
    // O rascunho foi limpo, então a lista de parentes começa vazia.
    await this.addKinshipButton.click();

    await this.name.fill(data.name);
    await this.cpf.fill(data.cpf);
    await this.occupation.fill(data.occupation);
    await this.type.fill(data.type);

    await (data.alive ? this.aliveYes : this.aliveNo).click();
    await expect(data.alive ? this.aliveYes : this.aliveNo).toBeChecked();

    if (data.isLegalGuardian) {
      await this.legalGuardian.check();
    }
  }

  async next(): Promise<void> {
    await this.nextButton.click();
  }
}
