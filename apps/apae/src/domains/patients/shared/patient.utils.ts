import { serializeCivilDate } from "@/lib/date";
import {
  MembersRegisterStep,
  type MembersRegisterState,
} from "@/domains/patients/hooks/register-context/types";
import type {
  PatientListQueryValues,
  PatientPayload,
} from "@/domains/patients/types/patient";

export function hasRequiredRegistrationFiles(
  additionals: Pick<MembersRegisterState["additionals"], "disability">,
): boolean {
  return additionals.disability.report instanceof File;
}

export function draftNeedsFileWarning(step: MembersRegisterStep): boolean {
  return step === MembersRegisterStep.PROFILE;
}

export type PatientRoleLabel = "Paciente" | "Aluno" | "Paciente e Aluno";

export function getPatientRoleLabel(person: {
  isPatient?: boolean | null;
  isStudent?: boolean | null;
}): PatientRoleLabel {
  const isPatient = person.isPatient ?? true;
  if (isPatient && person.isStudent) return "Paciente e Aluno";
  return person.isStudent ? "Aluno" : "Paciente";
}

export function buildPatientListQuery(
  values: PatientListQueryValues = {},
): URLSearchParams {
  const params = new URLSearchParams();

  const name = values.name?.trim();
  const disorder = values.disorder?.trim();
  const year = values.year?.trim();
  const city = values.city?.trim();
  const treatmentType = values.treatmentType?.trim();
  const status = values.status?.trim();

  if (name) params.append("name", name);
  if (disorder) params.append("disorder", disorder);
  if (year) params.append("year", year);
  if (city) params.append("city", city);
  if (treatmentType) params.append("treatmentType", treatmentType);
  if (status) params.append("status", status);

  params.append("page", String(values.page ?? 0));
  params.append("size", String(values.size ?? 10));

  return params;
}

function parseIncome(value?: string | null): number | null {
  const digits = value?.replace(/\D/g, "") ?? "";
  if (digits === "") return null;
  return parseInt(digits, 10) / 100;
}

export function toNullableString(value?: string | null): string | null {
  const trimmed = value?.trim();
  return trimmed ? trimmed : null;
}

export function mapParentProfessionToForm(value?: string | null): string {
  const trimmed = value?.trim();
  if (!trimmed || trimmed === "Não informado") {
    return "";
  }
  return value ?? "";
}

export function buildPatientPayload(
  state: MembersRegisterState,
): PatientPayload {
  const { personal, address, additionals, guardian, kinships, profile } = state;

  const hasRG = personal.rg.number.trim() !== "";

  const annualRegistryData = {
    bpc: additionals.bpc,
    diseases: additionals.diseases?.trim() || null,
    allergies: toNullableString(additionals.allergies),
    continuousMedication: toNullableString(additionals.medications),
    serviceArea: additionals.care.types.map((area: string) => ({ area })),
    familyIncome: parseIncome(additionals.householdIncome),
    year: new Date().getFullYear(),
    disorders: additionals.disability.types.map((name: string) => ({ name })),
    vaccines: (additionals.vaccines ?? [])
      .map((v) => v.trim())
      .filter((name) => name !== "" && name !== "Não informado")
      .map((name) => ({ name })),
  };

  return {
    fullName: personal.name || "Não informado",
    nationality: personal.birth.place || "Brasileiro",
    birthDate: personal.birth.date
      ? serializeCivilDate(personal.birth.date)
      : "",
    contact: personal.phone || null,
    birthCertificateNumber: personal.birth.certificate,
    registryOffice: personal.birth.registryOffice?.trim() || null,
    fls: personal.birth.fls?.trim() || null,
    book: personal.birth.book?.trim() || null,
    rg: hasRG ? personal.rg.number : null,
    issueDate: hasRG && personal.rg.issuing.date
      ? serializeCivilDate(personal.rg.issuing.date)
      : null,
    issuingAgency: hasRG ? personal.rg.issuing.body : null,
    cpf: personal.cpf,
    cns: personal.cns || "000 0000 0000 0000",
    nis: personal.nis || "",
    registrationDate: hasRG && personal.rg.issuing.date
      ? serializeCivilDate(personal.rg.issuing.date)
      : null,
    continuousMedication: toNullableString(additionals.medications),
    isStudent: profile.isStudent,
    isPatient: profile.isPatient,
    address: {
      city: address.city || "Não informado",
      cep: address.cep || "00000-000",
      state: address.state || "Não informado",
      neighborhood: address.neighborhood || "Não informado",
      street: address.street || "Não informado",
      number: address.number || "S/N",
      complement: address.complement || "",
    },
    guardian: {
      name: guardian.name || "Não informado",
      contact: guardian.contact?.trim() || null,
      kinship: guardian.kinship || "Não informado",
      address: {
        city: guardian.address.city || "Não informado",
        cep: guardian.address.cep || "00000-000",
        state: guardian.address.state || "Não informado",
        neighborhood: guardian.address.neighborhood || "Não informado",
        street: guardian.address.street || "Não informado",
        number: guardian.address.number || "SN",
        complement: guardian.address.complement || "",
      },
    },
    parents: kinships.map((k) => ({
      name: k.name || "Não informado",
      rg: k.rg || null,
      cpf: k.cpf || null,
      profession: toNullableString(k.occupation),
      isAlive: k.alive,
      kinship: k.type || "Pai/Mãe",
    })),
    annualRegistry: annualRegistryData,
  };
}

export interface ConflictError {
  field: string;
  message: string;
}

const PERSONAL_FIELDS = [
  "fullName",
  "cpf",
  "rg",
  "contact",
  "birth",
  "nationality",
  "cns",
  "nis",
  "phone",
  "name",
];

const ADDITIONALS_FIELDS = [
  "annualRegistry",
  "vaccine",
  "allergies",
  "diseases",
  "familyIncome",
  "householdIncome",
];

export function isSuccessStatus(status: number): boolean {
  return status === 201 || status === 200 || status === 204;
}

export function getConflictError(backendMessage: string): ConflictError {
  const msgLower = backendMessage.toLowerCase();

  if (msgLower.includes("rg") || msgLower.includes("identidade")) {
    return {
      field: "rg.number",
      message: "Este RG já está cadastrado no sistema.",
    };
  }
  if (msgLower.includes("cns")) {
    return { field: "cns", message: "Este CNS já está cadastrado no sistema." };
  }
  if (msgLower.includes("cpf")) {
    return { field: "cpf", message: "Este CPF já está cadastrado no sistema." };
  }
  return {
    field: "cpf",
    message: "CPF ou documento já cadastrado no sistema.",
  };
}

function includesAny(fieldLower: string, fields: string[]): boolean {
  return fields.some((f) => fieldLower.includes(f.toLowerCase()));
}

export function getStepForBackendField(
  backendField: string,
): MembersRegisterStep | undefined {
  const fieldLower = backendField.toLowerCase();

  if (includesAny(fieldLower, PERSONAL_FIELDS)) {
    return MembersRegisterStep.PERSONAL;
  }
  if (fieldLower.includes("parents") || fieldLower.includes("kinships")) {
    return MembersRegisterStep.KINSHIPS;
  }
  if (fieldLower.includes("address") && !fieldLower.includes("guardian")) {
    return MembersRegisterStep.ADDRESS;
  }
  if (includesAny(fieldLower, ADDITIONALS_FIELDS)) {
    return MembersRegisterStep.ADDITIONALS;
  }
  if (fieldLower.includes("reports")) {
    return MembersRegisterStep.ADDITIONALS;
  }
  if (fieldLower.includes("guardian")) {
    return MembersRegisterStep.GUARDIAN;
  }
  return undefined;
}

export function buildCreatePatientFormData(
  state: MembersRegisterState,
): FormData {
  const { additionals, profile, personal } = state;
  const patient = buildPatientPayload(state);
  patient.registrationDate = serializeCivilDate(new Date());

  const formData = new FormData();
  formData.append(
    "patient",
    new Blob([JSON.stringify(patient)], { type: "application/json" }),
  );

  if (profile.photo instanceof File) {
    formData.append("photo", profile.photo);
  }

  if (personal.cpfFile instanceof File) {
    formData.append("cpf", personal.cpfFile);
  }

  if (personal.birth.file instanceof File) {
    formData.append("birth_certificate", personal.birth.file);
  }

  if (personal.rg.file instanceof File) {
    formData.append("rg", personal.rg.file);
  }

  if (additionals.disability.report instanceof File) {
    formData.append("reports", additionals.disability.report);
  }

  return formData;
}
