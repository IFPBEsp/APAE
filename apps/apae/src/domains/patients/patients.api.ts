import { bffFetchJson } from "@/lib/bff-client";
import { Page } from "@/lib/pagination";
import { Patient } from "./types/patient";

const PAGE_SIZE = 100;

export async function getPatients(): Promise<Patient[]> {
  const all: Patient[] = [];

  for (let page = 0; ; page++) {
    const params = new URLSearchParams({
      isPatient: "true",
      page: String(page),
      size: String(PAGE_SIZE),
    });

    const data = await bffFetchJson<Page<Patient>>(
      `/apae-geral/api/patients?${params.toString()}`,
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
