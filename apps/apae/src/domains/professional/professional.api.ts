import { bffFetch, bffFetchJson } from "@/lib/bff-client";
import type { Page } from "@/lib/pagination";
import type { Professional } from "./professional.types";

const PROFESSIONALS_PATH = "/apae-geral/api/professionals";
const PAGE_SIZE = 100;

function fetchProfessionals<T>(query = "") {
  return bffFetchJson<T>(`${PROFESSIONALS_PATH}${query}`);
}

type GetHealthProfessionalsOptions = {
  active?: boolean;
};

async function fetchAllProfessionals(active?: boolean): Promise<Professional[]> {
  const all: Professional[] = [];

  for (let page = 0; ; page++) {
    const params = new URLSearchParams({
      page: String(page),
      size: String(PAGE_SIZE),
    });
    if (active !== undefined) {
      params.set("ativo", String(active));
    }

    const data = await fetchProfessionals<Page<Professional>>(
      `?${params.toString()}`,
    );

    all.push(...(data.content ?? []));

    if (
      data.last ||
      data.empty ||
      !data.content?.length ||
      (typeof data.totalPages === "number" && page + 1 >= data.totalPages)
    ) {
      break;
    }
  }

  return all;
}

export async function getAllProfessionals<T>(active?: boolean): Promise<T> {
  const content = await fetchAllProfessionals(active);

  return {
    content,
    totalElements: content.length,
    totalPages: 1,
    size: content.length,
    number: 0,
    first: true,
    last: true,
    empty: content.length === 0,
  } as T;
}

export async function getHealthProfessionals(
  options: GetHealthProfessionalsOptions = {},
): Promise<Professional[]> {
  return fetchAllProfessionals(options.active);
}

export async function getHealthProfessional(
  id: string,
): Promise<Professional> {
  return getProfessionalById<Professional>(id);
}

export async function inactivateProfessional(id: string) {
  return bffFetch(`${PROFESSIONALS_PATH}/${id}/inactivate`, {
    method: "PUT",
  });
}

export async function activateProfessional(id: string) {
  return bffFetch(`${PROFESSIONALS_PATH}/${id}/activate`, {
    method: "PUT",
  });
}

export async function createProfessional(formData: FormData) {
  return bffFetch(PROFESSIONALS_PATH, {
    method: "POST",
    body: formData,
  });
}

export async function updateProfessional(id: string, data: unknown) {
  return bffFetch(`${PROFESSIONALS_PATH}/${id}`, {
    method: "PUT",
    body: JSON.stringify(data),
  });
}

export async function getProfessionalById<T>(id: string) {
  return bffFetchJson<T>(`${PROFESSIONALS_PATH}/${id}`);
}

export async function getProfessionalDocuments<T>(id: string) {
  try {
    return await bffFetchJson<T>(`${PROFESSIONALS_PATH}/${id}/documents`);
  } catch {
    return [] as T;
  }
}

export async function updateProfessionalDocuments(id: string, formData: FormData) {
  return bffFetch(`${PROFESSIONALS_PATH}/${id}/documents`, {
    method: "PATCH",
    body: formData,
  });
}

export async function removeProfessionalDocument(
  professionalId: string,
  documentId: string,
) {
  const response = await bffFetch(
    `${PROFESSIONALS_PATH}/${professionalId}/documents/${documentId}`,
    { method: "DELETE" },
  );

  if (!response.ok) {
    const data = await response.json().catch(() => ({}));
    throw new Error(data.message || "Erro ao remover documento");
  }
}
