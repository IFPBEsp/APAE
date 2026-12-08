import { act, renderHook } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { bffFetchJson } from "@/lib/bff-client";
import type { Page } from "@/lib/pagination";
import type { PatientWithAbsences } from "@/domains/absences/types/absences.types";
import { useAbsencesList } from "./useAbsencesList";

vi.mock("@/lib/bff-client", () => ({ bffFetchJson: vi.fn() }));
vi.mock("react-toastify", () => ({ toast: { error: vi.fn() } }));

function makePage(content: PatientWithAbsences[], number: number, totalPages: number, totalElements: number): Page<PatientWithAbsences> {
  return {
    content,
    number,
    totalPages,
    totalElements,
    size: 6,
    length: content.length,
    first: number === 0,
    last: number === totalPages - 1,
    empty: content.length === 0,
  };
}

const stats = { totalPatients: 20, totalPatientsWithAbsences: 5 };
const maria = { patient: { id: "patient-1", fullName: "Maria Silva" }, absenceCount: 3 } as PatientWithAbsences;
const joao = { patient: { id: "patient-2", fullName: "João Pereira" }, absenceCount: 4 } as PatientWithAbsences;

describe("useAbsencesList", () => {
  beforeEach(() => {
    vi.useFakeTimers();
    vi.clearAllMocks();
    vi.mocked(bffFetchJson).mockImplementation(async (url) =>
      url.includes("with-absences") ? makePage([maria], 0, 2, 7) : stats,
    );
  });
  afterEach(() => vi.useRealTimers());

  it("busca pelo nome após o debounce e atualiza a lista e estatísticas", async () => {
    const { result } = renderHook(() => useAbsencesList());
    await act(async () => {
      await vi.advanceTimersByTimeAsync(300);
    });

    expect(bffFetchJson).toHaveBeenCalledWith(
      "/apae-geral/api/patients/with-absences?minAbsences=3&page=0&size=6&name=",
    );
    act(() => result.current.setSearchName("  Maria Silva  "));
    await act(async () => {
      await vi.advanceTimersByTimeAsync(300);
    });

    expect(bffFetchJson).toHaveBeenLastCalledWith(
      "/apae-geral/api/dashboard/overview?minAbsences=3",
    );
    expect(bffFetchJson).toHaveBeenCalledWith(
      "/apae-geral/api/patients/with-absences?minAbsences=3&page=0&size=6&name=Maria+Silva",
    );
    expect(result.current.patientsWithAbsences).toEqual([maria]);
    expect(result.current.statistics).toEqual(stats);
  });

  it("troca de página e atualiza a paginação", async () => {
    const { result } = renderHook(() => useAbsencesList());
    await act(async () => {
      await vi.advanceTimersByTimeAsync(300);
    });
    vi.mocked(bffFetchJson)
      .mockResolvedValueOnce(makePage([joao], 1, 2, 7))
      .mockResolvedValueOnce(stats);

    await act(async () => result.current.fetchData(1, ""));

    expect(bffFetchJson).toHaveBeenCalledWith(
      "/apae-geral/api/patients/with-absences?minAbsences=3&page=1&size=6&name=",
    );
    expect(result.current.patientsWithAbsences).toEqual([joao]);
    expect(result.current.pagination).toMatchObject({ currentPage: 1, totalPages: 2, totalItems: 7 });
    expect(result.current.loading).toBe(false);
  });
});
