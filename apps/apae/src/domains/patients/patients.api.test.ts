import { beforeEach, describe, expect, it, vi } from "vitest";
import type { Page } from "@/lib/pagination";
import type { Patient } from "./types/patient";

const { bffFetchJsonMock } = vi.hoisted(() => ({ bffFetchJsonMock: vi.fn() }));

vi.mock("@/lib/bff-client", () => ({
  bffFetchJson: bffFetchJsonMock,
}));

import { getPatients } from "./patients.api";

function makePatient(index: number): Patient {
  return {
    id: `patient-${index}`,
    fullName: `Paciente ${index}`,
  } as Patient;
}

function makePage(
  items: Patient[],
  pageNumber: number,
  totalPages: number,
  totalElements: number,
  last: boolean,
): Page<Patient> {
  return {
    content: items,
    totalElements,
    totalPages,
    size: items.length,
    length: items.length,
    number: pageNumber,
    first: pageNumber === 0,
    last,
    empty: items.length === 0,
  };
}

describe("getPatients", () => {
  beforeEach(() => {
    bffFetchJsonMock.mockReset();
  });

  it("carrega todos os pacientes em múltiplas páginas mantendo isPatient=true", async () => {
    const page0 = Array.from({ length: 100 }, (_, i) => makePatient(i));
    const page1 = Array.from({ length: 100 }, (_, i) => makePatient(100 + i));
    const page2 = Array.from({ length: 25 }, (_, i) => makePatient(200 + i));

    bffFetchJsonMock
      .mockResolvedValueOnce(makePage(page0, 0, 3, 225, false))
      .mockResolvedValueOnce(makePage(page1, 1, 3, 225, false))
      .mockResolvedValueOnce(makePage(page2, 2, 3, 225, true));

    const result = await getPatients();

    expect(bffFetchJsonMock).toHaveBeenCalledTimes(3);
    for (let page = 0; page < 3; page++) {
      const calledUrl = bffFetchJsonMock.mock.calls[page][0] as string;
      const [path, query = ""] = calledUrl.split("?");
      const params = new URLSearchParams(query);
      expect(path).toBe("/apae-geral/api/patients");
      expect(params.get("isPatient")).toBe("true");
      expect(params.get("page")).toBe(String(page));
      expect(params.get("size")).toBe("100");
    }

    expect(result).toHaveLength(225);
    expect(result[0].id).toBe("patient-0");
    expect(result[224].id).toBe("patient-224");
  });

  it("retorna lista vazia quando a API retorna página vazia", async () => {
    bffFetchJsonMock.mockResolvedValueOnce(makePage([], 0, 0, 0, true));

    const result = await getPatients();

    expect(bffFetchJsonMock).toHaveBeenCalledTimes(1);
    expect(result).toEqual([]);
  });
});
