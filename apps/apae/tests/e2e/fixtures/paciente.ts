import { join } from "node:path";

import { generateCpf } from "./cpf";
import { generateRg } from "./rg";

const DOCUMENT_PATH = join(__dirname, "documento.pdf");
const PHOTO_PATH = join(__dirname, "foto.jpg");

export type RgData = {
  number: string;
  issuingBody: string;
  issuingDate: string;
};

export type PersonalDocumentsData = {
  cpfPath?: string;
  rgPath?: string;
  birthCertificatePath?: string;
};

export type PersonalStepData = {
  name: string;
  cpf: string;
  phone?: string;
  cns: string;
  nis?: string;
  rg?: RgData;
  birthCertificate: string;
  registryOffice?: string;
  book?: string;
  sheet?: string;
  birthDate: string;
  birthPlace: string;
  documents?: PersonalDocumentsData;
};

export type KinshipStepData = {
  name: string;
  rg?: string;
  cpf?: string;
  alive: boolean;
  occupation?: string;
  type: string;
  isLegalGuardian: boolean;
  residesWithPatient?: boolean;
};

export type AddressStepData = {
  cep: string;
  state: string;
  city: string;
  neighborhood: string;
  street: string;
  number: string;
  noNumber?: boolean;
  complement?: string;
};

export type PatientAddressStepData = AddressStepData & {
  proofOfAddressPath?: string;
};

export type ResponsibleStepData = {
  name: string;
  contact?: string;
  kinship: string;
  address: AddressStepData;
};

export type SaudeSocialStepData = {
  diseases?: string;
  medications?: string;
  allergies?: string;
  reportPath: string;
  bpc: "Sim" | "Não";
  householdIncome?: string;
};

export type ProfileStepData = {
  photoPath?: string;
  isPatient: boolean;
  isStudent: boolean;
};

export type PatientData = {
  personal: PersonalStepData;
  kinships: KinshipStepData[];
  responsible: ResponsibleStepData;
  address?: PatientAddressStepData;
  saudeSocial: SaudeSocialStepData;
  profile: ProfileStepData;
};


export function buildPatientData(): PatientData {
  return {
    personal: {
      name: "Maria Clara Souza",
      cpf: generateCpf(),
      phone: "(83) 99777-1234",
      cns: "987 6543 2109 8765",
      nis: "12345678901",
      rg: {
        number: generateRg(),
        issuingBody: "SSP/PB",
        issuingDate: "15/03/2020",
      },
      birthCertificate: "12345601552015100012123123456712",
      birthDate: "20/08/2014",
      birthPlace: "Campina Grande",
      documents: {
        cpfPath: DOCUMENT_PATH,
        rgPath: DOCUMENT_PATH,
        birthCertificatePath: DOCUMENT_PATH,
      },
    },
    kinships: [
      {
        name: "Joana Souza Lima",
        rg: "7654321",
        cpf: generateCpf(),
        alive: true,
        occupation: "Professora",
        type: "Mãe",
        isLegalGuardian: true,
      },
      {
        name: "Carlos Souza Lima",
        rg: "1234567-X",
        cpf: generateCpf(),
        alive: false,
        occupation: "Pedreiro",
        type: "Pai",
        isLegalGuardian: false,
      },
    ],
    responsible: {
      name: "Joana Souza Lima",
      contact: "(83) 98666-4321",
      kinship: "Mãe",
      address: {
        cep: "58400-000",
        state: "PB",
        city: "Campina Grande",
        neighborhood: "Catolé",
        street: "Rua das Flores",
        number: "250",
        complement: "Casa B",
      },
    },
    address: {
      cep: "58135-000",
      state: "PB",
      city: "Esperança",
      neighborhood: "Centro",
      street: "Rua Sem Número",
      number: "",
      noNumber: true,
      complement: "Apartamento 101",
      proofOfAddressPath: DOCUMENT_PATH,
    },
    saudeSocial: {
      diseases: "Catapora",
      medications: "Paracetamol",
      allergies: "Alergia a abacaxi",
      reportPath: DOCUMENT_PATH,
      bpc: "Sim",
      householdIncome: "2.100,00",
    },
    profile: {
      photoPath: PHOTO_PATH,
      isPatient: true,
      isStudent: true,
    },
  };
}

export function buildResidesWithGuardianPatientData(): PatientData {
  return {
    personal: {
      name: "Pedro Henrique Alves",
      cpf: generateCpf(),
      cns: "111 2222 3333 4444",
      birthCertificate: "654321",
      registryOffice: "Cartório de Areial",
      book: "7",
      sheet: "89",
      birthDate: "02/02/2012",
      birthPlace: "Areial",
    },
    kinships: [
      {
        name: "Rita Alves Costa",
        alive: true,
        type: "Avó",
        isLegalGuardian: true,
        residesWithPatient: true,
      },
    ],
    responsible: {
      name: "Rita Alves Costa",
      kinship: "Avó",
      address: {
        cep: "58140-000",
        state: "PB",
        city: "Areial",
        neighborhood: "Zona Rural",
        street: "Sítio Boa Vista",
        number: "",
        noNumber: true,
      },
    },
    saudeSocial: {
      reportPath: DOCUMENT_PATH,
      bpc: "Não",
    },
    profile: {
      isPatient: false,
      isStudent: true,
    },
  };
}
