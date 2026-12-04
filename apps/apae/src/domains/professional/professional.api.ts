import { bffFetchJson } from "@/lib/bff-client";
import { Page } from "@/lib/pagination";
import { Professional } from "@/domains/professional/profissional.types";

const PAGE_SIZE = 100;
const MAX_PAGES = 50;

type GetHealthProfessionalsOptions = {
  active?: boolean;
};

export async function getHealthProfessionals(
  options: GetHealthProfessionalsOptions = {},
): Promise<Professional[]> {
  const all: Professional[] = [];

  for (let page = 0; page < MAX_PAGES; page++) {
    const params = new URLSearchParams({
      page: String(page),
      size: String(PAGE_SIZE),
    });
    if (options.active !== undefined) {
      params.set("ativo", String(options.active));
    }

    const data = await bffFetchJson<Page<Professional>>(
      `/apae-geral/api/professionals?${params.toString()}`,
    );

    all.push(...(data.content ?? []));

    if (data.last || data.empty) break;
  }

  return all;
}

export async function getHealthProfessional(
  id: string,
): Promise<Professional> {
  return bffFetchJson<Professional>(`/apae-geral/api/professionals/${id}`);
}

export async function getServiceAreas(): Promise<string[]> {
  const professionals = await getHealthProfessionals();
  const areas = professionals.map((p) => p.serviceArea?.area);
  return [...new Set(areas)].filter(Boolean) as string[];
}
