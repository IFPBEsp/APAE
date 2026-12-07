import { expect, type Locator, type Page } from "@playwright/test";

import type { KinshipStepData } from "../fixtures/paciente";


export class ParentescoPage {
  readonly heading: Locator;
  readonly addKinshipButton: Locator;
  readonly residesWithPatient: Locator;
  readonly nextButton: Locator;

  constructor(private readonly page: Page) {
    this.heading = page.getByRole("heading", { name: "Dados dos Parentes" });
    this.addKinshipButton = page.getByRole("button", { name: "Adicionar Parente" });
    this.residesWithPatient = page.getByRole("checkbox", {
      name: "Esse Responsável Legal reside junto com o Paciente?",
    });
    this.nextButton = page.getByRole("button", { name: "Próximo" });
  }

  get names(): Locator {
    return this.page.getByLabel("Nome Completo *", { exact: true });
  }

  name(index: number): Locator {
    return this.names.nth(index);
  }

  rg(index: number): Locator {
    return this.page.getByLabel("RG do parente", { exact: true }).nth(index);
  }

  cpf(index: number): Locator {
    return this.page.getByLabel("CPF do parente", { exact: true }).nth(index);
  }

  occupation(index: number): Locator {
    return this.page.getByLabel("Profissão?", { exact: true }).nth(index);
  }

  type(index: number): Locator {
    return this.page.getByLabel("Parentesco *", { exact: true }).nth(index);
  }

  aliveYes(index: number): Locator {
    return this.page.getByRole("checkbox", { name: "Sim", exact: true }).nth(index);
  }

  aliveNo(index: number): Locator {
    return this.page.getByRole("checkbox", { name: "Não", exact: true }).nth(index);
  }

  legalGuardian(index: number): Locator {
    return this.page
      .getByRole("checkbox", {
        name: "Este parente é o Responsável Legal do paciente?",
      })
      .nth(index);
  }

  removeButton(index: number): Locator {
    return this.page.getByRole("button", { name: "Remover parente" }).nth(index);
  }

  async expectLoaded(): Promise<void> {
    await expect(this.page).toHaveURL(/\/patients\/create\/kinships$/);
    await expect(this.heading).toBeVisible();
  }

  async addKinship(): Promise<number> {
    const index = await this.names.count();
    await this.addKinshipButton.click();
    await expect(this.names).toHaveCount(index + 1);
    return index;
  }

  async removeKinship(index: number): Promise<void> {
    const count = await this.names.count();
    await this.removeButton(index).click();
    await expect(this.names).toHaveCount(count - 1);
  }

  async fillKinship(index: number, data: KinshipStepData): Promise<void> {
    await this.name(index).fill(data.name);
    if (data.rg) await this.rg(index).fill(data.rg);
    if (data.cpf) await this.cpf(index).fill(data.cpf);
    if (data.occupation) await this.occupation(index).fill(data.occupation);
    await this.type(index).fill(data.type);

    const alive = data.alive ? this.aliveYes(index) : this.aliveNo(index);
    await alive.click();
    await expect(alive).toBeChecked();
    await expect(data.alive ? this.aliveNo(index) : this.aliveYes(index)).not.toBeChecked();

    if (!data.alive) {
      await expect(this.legalGuardian(index)).toBeDisabled();
      return;
    }

    if (data.isLegalGuardian) {
      await this.legalGuardian(index).check();
      await expect(this.residesWithPatient).toBeVisible();

      if (data.residesWithPatient) {
        await this.residesWithPatient.check();
        await expect(this.residesWithPatient).toBeChecked();
      }
    }
  }

  async fill(kinships: KinshipStepData[]): Promise<void> {
    await expect(this.names).toHaveCount(0);

    for (const kinship of kinships) {
      const index = await this.addKinship();
      await this.fillKinship(index, kinship);
    }
  }

  async next(): Promise<void> {
    await this.nextButton.click();
  }
}
