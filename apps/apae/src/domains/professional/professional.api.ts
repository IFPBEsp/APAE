import { bffFetchJson } from "@/lib/bff-client";
import { Page } from "@/lib/pagination";
import { Professional } from "@/domains/professional/profissional.types";

export async function getHealthProfessionals(): Promise<Professional[]> {
  const data = await bffFetchJson<Page<Professional>>(`/apae-geral/api/professionals?page=0&size=100`);
  return data.content || [];
}

export async function getHealthProfessional(
  id: string,
): Promise<Professional> {
  return bffFetchJson<Professional>(`/apae-geral/api/professionals/${id}`);
}
