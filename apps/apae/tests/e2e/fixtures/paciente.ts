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

export type PatientData = {
  personal: PersonalStepData;
  kinship: KinshipStepData;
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
  };
}
