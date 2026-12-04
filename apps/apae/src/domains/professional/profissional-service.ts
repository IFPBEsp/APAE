"use client";

import { bffFetch, bffFetchJson } from "@/lib/bff-client";

const PAGE_SIZE = 100;
const MAX_PAGES = 50;

type PageResponse<T> = {
  content: T[];
  totalElements?: number;
  totalPages?: number;
  last?: boolean;
  empty?: boolean;
};

export async function getAllProfessionals<T>(active?: boolean): Promise<T> {
  const content: unknown[] = [];

  for (let page = 0; page < MAX_PAGES; page++) {
    const params = new URLSearchParams({
      page: String(page),
      size: String(PAGE_SIZE),
    });
    if (active !== undefined) params.set("ativo", String(active));

    const data = await bffFetchJson<PageResponse<unknown>>(
      `/apae-geral/api/professionals?${params.toString()}`,
    );

    content.push(...(data.content ?? []));

    if (data.last || data.empty || !data.content?.length) break;
  }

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


export async function inactivateProfessional(id: string) {
  return bffFetch(`/apae-geral/api/professionals/${id}/inactivate`, {
    method: "PUT",
  });
}

export async function activateProfessional(id: string) {
  return bffFetch(`/apae-geral/api/professionals/${id}/activate`, {
    method: "PUT",
  });
}

export async function createProfessional(formData: FormData) {
  return bffFetch("/apae-geral/api/professionals", {
    method: "POST",
    body: formData,
  });
}

export async function updateProfessional(id: string, data: unknown) {
  return bffFetch(`/apae-geral/api/professionals/${id}`, {
    method: "PUT",
    body: JSON.stringify(data),
  });
}

export async function getProfessionalById<T>(id: string) {
  return bffFetchJson<T>(`/apae-geral/api/professionals/${id}`);
}

export async function getProfessionalDocuments<T>(id: string) {
  try {
    return await bffFetchJson<T>(`/apae-geral/api/professionals/${id}/documents`);
  } catch {
    return [] as T;
  }
}

export async function updateProfessionalDocuments(id: string, formData: FormData) {
  return bffFetch(`/apae-geral/api/professionals/${id}/documents`, {
    method: "PATCH",
    body: formData,
  });
}

export async function removeProfessionalDocument(
  professionalId: string,
  documentId: string,
) {
  const response = await bffFetch(
    `/apae-geral/api/professionals/${professionalId}/documents/${documentId}`,
    { method: "DELETE" },
  );

  if (!response.ok) {
    const data = await response.json().catch(() => ({}));
    throw new Error(data.message || "Erro ao remover documento");
  }
}
