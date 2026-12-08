import type { DocumentWithUrl } from "@/domains/documents/documents.types";
import type { MembersRegisterState } from "@/domains/patients/hooks/register-context/types";
import { bffFetch, bffFetchJson } from "@/lib/bff-client";

export type PersonalDocumentType =
  | "CPF"
  | "RG"
  | "BIRTH_CERTIFICATE"
  | "PROOF_OF_ADDRESS";

export type ExistingPersonalDocuments = Partial<
  Record<PersonalDocumentType, DocumentWithUrl>
>;

export type SyncPatientPersonalDocumentsResult =
  | { ok: true }
  | { ok: false; errorMessage: string };

const PERSONAL_DOCUMENT_TYPES = new Set<PersonalDocumentType>([
  "CPF",
  "RG",
  "BIRTH_CERTIFICATE",
  "PROOF_OF_ADDRESS",
]);

function isPersonalDocumentType(type: string): type is PersonalDocumentType {
  return PERSONAL_DOCUMENT_TYPES.has(type as PersonalDocumentType);
}

function extractErrorMessage(data: unknown, fallback: string): string {
  if (!data || typeof data !== "object") {
    return fallback;
  }

  const record = data as {
    message?: string | { message?: string };
    error?: string;
  };

  if (typeof record.message === "string" && record.message.trim() !== "") {
    return record.message;
  }

  if (
    record.message &&
    typeof record.message === "object" &&
    typeof record.message.message === "string" &&
    record.message.message.trim() !== ""
  ) {
    return record.message.message;
  }

  if (typeof record.error === "string" && record.error.trim() !== "") {
    return record.error;
  }

  return fallback;
}

export function indexPersonalDocumentsByType(
  documents: DocumentWithUrl[],
): ExistingPersonalDocuments {
  const indexed: ExistingPersonalDocuments = {};

  for (const doc of documents) {
    if (!isPersonalDocumentType(doc.type)) {
      continue;
    }

    const current = indexed[doc.type];
    if (!current || Number(doc.year) > Number(current.year)) {
      indexed[doc.type] = doc;
    }
  }

  return indexed;
}

export async function fetchPatientPersonalDocuments(
  patientId: string,
): Promise<ExistingPersonalDocuments> {
  const data = await bffFetchJson<DocumentWithUrl[]>(
    `/apae-geral/api/patients/${patientId}/documents?category=personal`,
    { cache: "no-store" },
  );

  return indexPersonalDocumentsByType(Array.isArray(data) ? data : []);
}

export interface SyncPatientPersonalDocumentsParams {
  patientId: string;
  personal: MembersRegisterState["personal"];
  address: MembersRegisterState["address"];
  existingDocuments?: ExistingPersonalDocuments;
  onUploaded?: (type: PersonalDocumentType) => void;
}

export async function syncPatientPersonalDocuments({
  patientId,
  personal,
  address,
  existingDocuments,
  onUploaded,
}: SyncPatientPersonalDocumentsParams): Promise<SyncPatientPersonalDocumentsResult> {
  const slots: Array<{
    type: PersonalDocumentType;
    label: string;
    file?: File;
  }> = [
    { type: "CPF", label: "cópia do CPF", file: personal.cpfFile },
    { type: "RG", label: "cópia do RG", file: personal.rg.file },
    {
      type: "BIRTH_CERTIFICATE",
      label: "cópia da certidão de nascimento",
      file: personal.birth.file,
    },
    {
      type: "PROOF_OF_ADDRESS",
      label: "comprovante de residência",
      file: address.proofOfAddress,
    },
  ];

  const selectedSlots = slots.filter(
    (slot): slot is { type: PersonalDocumentType; label: string; file: File } =>
      slot.file instanceof File,
  );

  if (selectedSlots.length === 0) {
    return { ok: true };
  }

  for (const item of selectedSlots) {
    const fallbackMessage = `Erro ao enviar ${item.label}.`;
    const existing = existingDocuments?.[item.type];

    try {
      const formData = new FormData();
      formData.append("file", item.file);

      let response: Response;
      if (existing?.id) {
        response = await bffFetch(
          `/apae-geral/api/patients/${patientId}/documents/${existing.id}`,
          { method: "PATCH", body: formData },
        );
      } else {
        formData.append("category", "PERSONAL");
        formData.append("type", item.type);
        response = await bffFetch(
          `/apae-geral/api/patients/${patientId}/documents`,
          { method: "POST", body: formData },
        );
      }

      if (!response.ok) {
        const errorData = await response.json().catch(() => ({}));
        return {
          ok: false,
          errorMessage: extractErrorMessage(errorData, fallbackMessage),
        };
      }

      onUploaded?.(item.type);
    } catch {
      return {
        ok: false,
        errorMessage: fallbackMessage,
      };
    }
  }

  return { ok: true };
}
