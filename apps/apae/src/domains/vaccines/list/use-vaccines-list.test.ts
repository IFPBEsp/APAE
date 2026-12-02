import { describe, it, expect, vi, beforeEach } from "vitest";
import { renderHook, waitFor, act } from "@testing-library/react";
import { toast } from "react-toastify";
import { bffFetchJson } from "@/lib/bff-client";
import type { Page } from "@/lib/pagination";
import type { Vaccine } from "../vaccines.types";
import { useVaccinesList } from "./use-vaccines-list";

const deleteVaccineMock = vi.fn();

vi.mock("@/lib/bff-client", () => ({
  bffFetchJson: vi.fn(),
}));

vi.mock("react-toastify", () => ({
  toast: { success: vi.fn(), error: vi.fn() },
}));

vi.mock("@/domains/vaccines/use-vaccines", () => ({
  useVaccinesContext: () => ({
    deleteVaccine: deleteVaccineMock,
  }),
}));

function createDeferred<T>() {
  let resolve!: (value: T | PromiseLike<T>) => void;
  let reject!: (reason?: unknown) => void;
  const promise = new Promise<T>((res, rej) => {
    resolve = res;
    reject = rej;
  });
  return { promise, resolve, reject };
}

const makePage = (
  content: Vaccine[],
  totalPages = 1,
  totalElements = content.length,
  pageNumber = 0,
  pageSize = 10,
): Page<Vaccine> => ({
  content,
  length: content.length,
  totalPages,
  totalElements,
  size: pageSize,
  number: pageNumber,
  first: pageNumber === 0,
  last: pageNumber >= totalPages - 1,
  empty: content.length === 0,
});

const vaccinesMock: Vaccine[] = [
  { id: "1", name: "BCG", hasPatient: false },
  { id: "2", name: "Hepatite B", hasPatient: true },
];

describe("useVaccinesList", () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it("envia name, page e size na consulta paginada e atualiza conteúdo, totalPages e totalElements", async () => {
    vi.mocked(bffFetchJson).mockResolvedValueOnce(
      makePage(vaccinesMock, 3, 25, 1, 10),
    );

    const { result } = renderHook(() =>
      useVaccinesList({ name: "Hep", page: 1, size: 10 }),
    );

    await waitFor(() => {
      expect(result.current.loading).toBe(false);
    });

    expect(bffFetchJson).toHaveBeenCalledWith(
      "/apae-geral/api/vaccines?name=Hep&page=1&size=10",
      expect.objectContaining({ signal: expect.any(AbortSignal) }),
    );
    expect(result.current.vaccines).toEqual(vaccinesMock);
    expect(result.current.totalPages).toBe(3);
    expect(result.current.totalElements).toBe(25);
  });

  it("trata o caso de página vazia sem enviar o parâmetro name quando está em branco", async () => {
    vi.mocked(bffFetchJson).mockResolvedValueOnce(makePage([], 0, 0, 0, 10));

    const { result } = renderHook(() =>
      useVaccinesList({ name: "", page: 0, size: 10 }),
    );

    await waitFor(() => {
      expect(result.current.loading).toBe(false);
    });

    expect(bffFetchJson).toHaveBeenCalledWith(
      "/apae-geral/api/vaccines?page=0&size=10",
      expect.objectContaining({ signal: expect.any(AbortSignal) }),
    );
    expect(result.current.vaccines).toEqual([]);
    expect(result.current.totalPages).toBe(0);
    expect(result.current.totalElements).toBe(0);
  });

  it("refaz a consulta da página após excluir uma vacina com sucesso", async () => {
    const updatedList: Vaccine[] = [
      { id: "2", name: "Hepatite B", hasPatient: true },
    ];
    vi.mocked(bffFetchJson)
      .mockResolvedValueOnce(makePage(vaccinesMock, 1, 2))
      .mockResolvedValueOnce(makePage(updatedList, 1, 1));
    deleteVaccineMock.mockResolvedValueOnce(undefined);

    const { result } = renderHook(() =>
      useVaccinesList({ name: "", page: 0, size: 10 }),
    );

    await waitFor(() => {
      expect(result.current.vaccines).toEqual(vaccinesMock);
    });

    await act(async () => {
      await result.current.deleteVaccine("1");
    });

    expect(deleteVaccineMock).toHaveBeenCalledWith({ id: "1" });
    expect(bffFetchJson).toHaveBeenCalledTimes(2);
    expect(result.current.vaccines).toEqual(updatedList);
    expect(result.current.totalElements).toBe(1);
  });

  it("exibe mensagem de erro via toast quando a consulta falha", async () => {
    const consoleErrorSpy = vi
      .spyOn(console, "error")
      .mockImplementation(() => {});
    vi.mocked(bffFetchJson).mockRejectedValueOnce(
      new Error("Falha ao buscar vacinas"),
    );

    const { result } = renderHook(() =>
      useVaccinesList({ name: "", page: 0, size: 10 }),
    );

    await waitFor(() => {
      expect(result.current.loading).toBe(false);
    });

    expect(toast.error).toHaveBeenCalledWith("Falha ao buscar vacinas");
    consoleErrorSpy.mockRestore();
  });

  it("descarta a resposta de uma consulta antiga quando uma mais nova já foi concluída (respostas fora de ordem)", async () => {
    const oldRequest = createDeferred<Page<Vaccine>>();
    const newRequest = createDeferred<Page<Vaccine>>();

    const oldResult: Vaccine[] = [{ id: "1", name: "BCG", hasPatient: false }];
    const newResult: Vaccine[] = [
      { id: "2", name: "Hepatite B", hasPatient: true },
    ];

    vi.mocked(bffFetchJson)
      .mockReturnValueOnce(oldRequest.promise)
      .mockReturnValueOnce(newRequest.promise);

    const { result, rerender } = renderHook(
      ({ name }) => useVaccinesList({ name, page: 0, size: 10 }),
      { initialProps: { name: "B" } },
    );

    rerender({ name: "Hep" });

    await act(async () => {
      newRequest.resolve(makePage(newResult, 1, 1));
      await newRequest.promise;
    });

    await waitFor(() => {
      expect(result.current.vaccines).toEqual(newResult);
    });

    await act(async () => {
      oldRequest.resolve(makePage(oldResult, 2, 15));
      await oldRequest.promise;
    });

    expect(result.current.vaccines).toEqual(newResult);
    expect(result.current.totalPages).toBe(1);
    expect(result.current.totalElements).toBe(1);
  });

  it("não exibe mensagem de erro quando a consulta é cancelada (AbortError)", async () => {
    const abortError = new DOMException("The operation was aborted.", "AbortError");
    vi.mocked(bffFetchJson).mockRejectedValueOnce(abortError);

    renderHook(() => useVaccinesList({ name: "", page: 0, size: 10 }));

    await waitFor(() => {
      expect(bffFetchJson).toHaveBeenCalledTimes(1);
    });

    expect(toast.error).not.toHaveBeenCalled();
  });
});
