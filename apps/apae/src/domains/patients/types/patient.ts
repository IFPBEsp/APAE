export interface PatientAddress {
  city: string;
  cep: string;
  state: string;
  neighborhood: string;
  street: string;
  number: string;
  complement: string;
}

export type PatientAddressSummary = Pick<PatientAddress, "city"> &
  Partial<Omit<PatientAddress, "city">>;

export type PatientGuardianAddress = PatientAddress;

export interface PatientGuardian {
  name: string;
  contact: string | null;
  kinship: string;
  address?: PatientGuardianAddress;
}

export interface PatientParentPayload {
  name: string;
  rg: string | null;
  cpf: string | null;
  profession: string | null;
  isAlive: boolean;
  kinship: string;
}

export interface PatientParent extends PatientParentPayload {
  id: string;
}

export interface PatientAnnualRegistry {
  bpc: boolean;
  diseases: string | null;
  continuousMedication: string | null;
  serviceArea: { area: string }[];
  familyIncome: number | null;
  year: number;
  disorders: { name: string }[];
}

export interface PatientPayload {
  fullName: string;
  nationality: string;
  birthDate: string | null;
  contact: string | null;
  birthCertificateNumber: string;
  registryOffice: string | null;
  fls: string | null;
  book: string | null;
  rg: string | null;
  issueDate: string | null;
  issuingAgency: string | null;
  cpf: string;
  cns: string;
  nis: string;
  registrationDate: Date | string | null;
  allergies: string | null;
  continuousMedication: string | null;
  isStudent: boolean;
  isPatient: boolean;
  address: PatientAddress;
  guardian: {
    name: string;
    contact: string | null;
    kinship: string;
    address: PatientGuardianAddress;
  };
  parents: PatientParentPayload[];
  vaccineNames: { name: string }[];
  annualRegistry: PatientAnnualRegistry;
}

export type PatientStatus = "active" | "inactive";

export interface PatientListQueryValues {
  name?: string;
  disorder?: string;
  year?: string;
  city?: string;
  treatmentType?: string;
  status?: PatientStatus | "";
  page?: number;
  size?: number;
}

export interface Patient {
  id: string;
  fullName: string;
  cpf: string;
  rg: string;
  cns: string;
  nis: string;
  birthDate: string;
  contact: string;
  photoUrl?: string;
  isStudent: boolean;
  isPatient: boolean;
  isDeleted: boolean;
  address?: PatientAddressSummary;
}

export interface PatientResponse {
  id: string;
  fullName: string;
  nationality: string;
  birthDate: string;
  birthplace?: string;
  contact: string;
  birthCertificateNumber: string;
  registryOffice: string;
  fls: string;
  book: string;
  rg: string;
  issueDate: string;
  issuingAgency: string;
  cpf: string;
  cns: string;
  nis: string;
  registrationDate: string;
  allergies: string;
  isStudent: boolean;
  isPatient: boolean;
  photoUrl?: string;
  isDeleted: boolean;
  address?: PatientAddress;
  guardian?: PatientGuardian;
  parents?: PatientParent[];
  vaccineNames?: { name: string }[];
}

export interface PatientCardData {
  isDeleted?: boolean;
  isStudent?: boolean;
  isPatient?: boolean;
  id: string;
  photoUrl: string | null;
  fullName: string | null;
  cpf: string | null;
  contact: string | null;
  address: {
    city: string | null;
  } | null;
}
