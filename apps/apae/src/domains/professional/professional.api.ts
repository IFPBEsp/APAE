import { bffFetch, bffFetchJson } from "@/lib/bff-client";
import type { Page } from "@/lib/pagination";
import type { Professional } from "./professional.types";

const PROFESSIONALS_PATH = "/apae-geral/api/professionals";

function fetchProfessionals<T>(query = "") {
  return bffFetchJson<T>(`${PROFESSIONALS_PATH}${query}`);
}

export async function getAllProfessionals<T>(active?: boolean) {
  return fetchProfessionals<T>(active === undefined ? "" : `?ativo=${active}`);
}

export async function getHealthProfessionals(): Promise<Professional[]> {
  const data = await fetchProfessionals<Page<Professional>>("?page=0&size=100");
  return data.content || [];
}

export async function getHealthProfessional(
  id: string,
): Promise<Professional> {
  return getProfessionalById<Professional>(id);
}

export async function getServiceAreas(): Promise<string[]> {
  const professionals = await getHealthProfessionals();
  const areas = professionals.map((p) => p.serviceArea?.area);
  return [...new Set(areas)].filter(Boolean) as string[];
}

/*export async function deleteProfessional(id: string) {
  const response = await fetch(API_URL + `/professionals/${id}`, {
    method: "DELETE",
  });
  return response;
}*/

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
