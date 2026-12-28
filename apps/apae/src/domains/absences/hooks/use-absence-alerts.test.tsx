import { act, renderHook, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { bffFetchJson } from "@/lib/bff-client";
import { useAbsenceAlerts } from "./use-absence-alerts";

vi.mock("@/lib/bff-client", () => ({ bffFetchJson: vi.fn() }));

describe("useAbsenceAlerts", () => {
  beforeEach(() => vi.clearAllMocks());

  it("carrega os ids de pacientes em alerta", async () => {
    vi.mocked(bffFetchJson).mockResolvedValueOnce(["patient-1", "patient-2"]);
    const { result } = renderHook(() => useAbsenceAlerts());

    await waitFor(() => expect(result.current.isLoading).toBe(false));

    expect(bffFetchJson).toHaveBeenCalledWith("/apae-geral/api/patients/absence-alert-ids");
    expect(result.current.alertPatientIds).toEqual(new Set(["patient-1", "patient-2"]));
  });

  it("mantém ids vazios e encerra o carregamento quando a API falha", async () => {
    const consoleError = vi.spyOn(console, "error").mockImplementation(() => {});
    vi.mocked(bffFetchJson).mockRejectedValueOnce(new Error("Falha na API"));
    const { result } = renderHook(() => useAbsenceAlerts());

    await waitFor(() => expect(result.current.isLoading).toBe(false));

    expect(result.current.alertPatientIds).toEqual(new Set());
    consoleError.mockRestore();
  });

  it("permite atualizar os alertas", async () => {
    vi.mocked(bffFetchJson)
      .mockResolvedValueOnce(["patient-1"])
      .mockResolvedValueOnce(["patient-3"]);
    const { result } = renderHook(() => useAbsenceAlerts());
    await waitFor(() => expect(result.current.alertPatientIds).toEqual(new Set(["patient-1"])));

    await act(async () => result.current.refreshAlerts());

    expect(result.current.alertPatientIds).toEqual(new Set(["patient-3"]));
    expect(bffFetchJson).toHaveBeenCalledTimes(2);
  });
});
