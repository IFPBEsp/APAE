import type { ExistingPersonalDocuments } from "@/domains/patients/shared/personal-documents";

export interface PersonalData {
  name: string;
  cpf: string;
  cpfFile?: File;
  phone: string;
  rg: {
    number: string;
    issuing: { body: string; date: Date | null };
    file?: File;
  };
  cns: string;
  nis: string;
  birth: {
    certificate: string;
    date: Date | null;
    place: string;
    file?: File;
    registryOffice?: string;
    book?: string;
    fls?: string;
  };
}

export interface KinshipData {
  type: string;
  rg: string;
  cpf: string;
  alive: boolean;
  name: string;
  occupation?: string;
  isLegalGuardian?: boolean;
}

export interface AddressData {
  cep: string;
  state: string;
  city: string;
  neighborhood: string;
  street: string;
  noNumber?: boolean;
  number: string;
  complement?: string;
  district: string;
  proofOfAddress?: File;
}

export interface AdditionalsData {
  id?: string;
  diseases?: string;
  medications?: string | null;
  vaccines: string[];
  allergies: string;
  disability: { types: string[]; report: File | string | undefined };
  care: { types: string[] };
  bpc: boolean;
  householdIncome: string;
}

export interface GuardianData {
  address: AddressData;
  name: string;
  kinship: string;
  contact?: string;
  residesWithPatient?: boolean;
}

export interface ProfileData {
  photo: File | string | undefined;
  isPatient: boolean;
  isStudent: boolean;
}

export enum MembersRegisterStep {
  PERSONAL = "personal",
  KINSHIPS = "kinships",
  ADDRESS = "address",
  ADDITIONALS = "additionals",
  GUARDIAN = "guardian",
  PROFILE = "profile",
}

export interface MembersRegisterState {
  personal: PersonalData;
  kinships: KinshipData[];
  address: AddressData;
  additionals: AdditionalsData;
  guardian: GuardianData;
  profile: ProfileData;
  existingPersonalDocuments?: ExistingPersonalDocuments;
  step: MembersRegisterStep;
}

export interface MembersRegisterContextData {
  state: MembersRegisterState;
  setters: {
    setPersonalData: (data: Partial<PersonalData>) => void;
    setKinshipsData: (data: KinshipData[]) => void;
    setAddressData: (data: Partial<AddressData>) => void;
    setAdditionalsData: (data: Partial<AdditionalsData>) => void;
    setGuardianData: (data: Partial<GuardianData>) => void;
    setProfileData: (data: Partial<ProfileData>) => void;
    setStep: (step: MembersRegisterStep) => void;
    loadAllData: (data: MembersRegisterState) => void;
  };
  register: (id?: string) => Promise<{ status: number; data: Record<string, unknown> }>;
}
