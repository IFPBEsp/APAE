import { join } from "node:path";

import { generateCpf } from "./cpf";

export type PersonalStepData = {
  name: string;
  cpf: string;
  phone: string;
  cns: string;
  birthCertificate: string;
  /** Exigidos pela tela quando a certidão tem menos de 32 dígitos (modelo antigo). */
  registryOffice: string;
  book: string;
  sheet: string;
  birthDate: string;
  birthPlace: string;
};

export type KinshipStepData = {
  name: string;
  cpf: string;
  alive: boolean;
  occupation: string;
  type: string;
  isLegalGuardian: boolean;
};

export type AddressStepData = {
  cep: string;
  state: string;
  city: string;
  neighborhood: string;
  street: string;
  number: string;
  complement?: string;
};

export type ResponsibleStepData = {
  name: string;
  contact: string;
  kinship: string;
  address: AddressStepData;
};

export type PatientData = {
  personal: PersonalStepData;
  kinship: KinshipStepData;
  responsible: ResponsibleStepData;
  address: AddressStepData;
  saudeSocial: SaudeSocialStepData;
  profile: ProfileStepData;
};

export type SaudeSocialStepData = {
  diseases: string;
  medications: string;
  allergies: string;
  /** Caminho absoluto do laudo (deficiência). */
  reportPath: string;
  bpc: "Sim" | "Não";
  householdIncome: string;
};

export type ProfileStepData = {
  /** Caminho absoluto da foto. */
  photoPath: string;
  role: "Paciente" | "Aluno";
};

/**
 * Massa de referência do CT-PAC-01 (`02-cadastro-paciente.md`). Os CPFs são
 * gerados a cada chamada para que o cadastro não colida com execuções anteriores.
 */
export function buildPatientData(): PatientData {
  return {
    personal: {
      name: "João Pedro Silva",
      cpf: generateCpf(),
      phone: "(83) 99999-0000",
      cns: "123 4567 8901 2345",
      birthCertificate: "123456",
      registryOffice: "Cartório de Esperança",
      book: "12",
      sheet: "34",
      birthDate: "10/05/2015",
      birthPlace: "Esperança",
    },
    kinship: {
      name: "Ana Maria Silva",
      cpf: generateCpf(),
      alive: true,
      occupation: "Agricultora",
      type: "Mãe",
      isLegalGuardian: true,
    },
    responsible: {
      name: "Ana Maria Silva",
      contact: "(83) 98888-0000",
      kinship: "Mãe",
      address: {
        cep: "58135-000",
        state: "PB",
        city: "Esperança",
        neighborhood: "Centro",
        street: "Rua do Responsável",
        number: "10",
      },
    },
    address: {
      cep: "58135-000",
      state: "PB",
      city: "Esperança",
      neighborhood: "Centro",
      street: "Rua Principal",
      number: "100",
    },
    saudeSocial: {
      diseases: "Nenhuma",
      medications: "Nenhuma",
      allergies: "Nenhuma",
      reportPath: join(__dirname, "documento.pdf"),
      bpc: "Não",
      householdIncome: "1.500,00",
    },
    profile: {
      photoPath: join(__dirname, "foto.jpg"),
      role: "Paciente",
    },
  };
}
