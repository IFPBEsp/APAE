import { act, renderHook } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { toast } from "react-toastify";
import { justifyAbsence, uploadJustificationDocument } from "@/domains/absences/absences.api";
import { useJustifyAbsence } from "./useJustifyAbsence";

vi.mock("@/domains/absences/absences.api", () => ({
  justifyAbsence: vi.fn(),
  uploadJustificationDocument: vi.fn(),
}));
vi.mock("react-toastify", () => ({ toast: { error: vi.fn() } }));

describe("useJustifyAbsence", () => {
  const reloadMock = vi.fn();

  beforeEach(() => {
    vi.clearAllMocks();
    vi.stubGlobal("window", {
      ...window,
      location: { ...window.location, reload: reloadMock },
    });
  });

  it("envia o documento antes da justificativa e limpa o formulário", async () => {
    vi.mocked(uploadJustificationDocument).mockResolvedValueOnce("document-1");
    vi.mocked(justifyAbsence).mockResolvedValueOnce({} as never);
    const file = new File(["x"], "comprovante.pdf");
    const { result } = renderHook(() => useJustifyAbsence());

    act(() => {
      result.current.setJustifyingAbsence({ id: "absence-1", patientId: "patient-1" });
      result.current.setJustificationText("Consulta médica");
      result.current.setFile(file);
    });
    await act(async () => result.current.handleJustifyAbsence());

    expect(uploadJustificationDocument).toHaveBeenCalledWith("patient-1", file);
    expect(justifyAbsence).toHaveBeenCalledWith("absence-1", "Consulta médica", "document-1");
    expect(result.current.justifyingAbsence).toBeNull();
    expect(result.current.justificationText).toBe("");
    expect(result.current.file).toBeNull();
    expect(reloadMock).toHaveBeenCalledOnce();
    expect(result.current.isSubmittingJustification).toBe(false);
  });

  it("envia justificativa sem documento", async () => {
    vi.mocked(justifyAbsence).mockResolvedValueOnce({} as never);
    const { result } = renderHook(() => useJustifyAbsence());
    act(() => {
      result.current.setJustifyingAbsence({ id: "absence-2", patientId: "patient-2" });
      result.current.setJustificationText("Motivo informado");
    });

    await act(async () => result.current.handleJustifyAbsence());

    expect(uploadJustificationDocument).not.toHaveBeenCalled();
    expect(justifyAbsence).toHaveBeenCalledWith("absence-2", "Motivo informado", null);
    expect(reloadMock).toHaveBeenCalledOnce();
  });

  it("mostra a falha do upload e não envia a justificativa", async () => {
    const consoleError = vi.spyOn(console, "error").mockImplementation(() => {});
    vi.mocked(uploadJustificationDocument).mockRejectedValueOnce(new Error("Upload recusado"));
    const { result } = renderHook(() => useJustifyAbsence());
    act(() => {
      result.current.setJustifyingAbsence({ id: "absence-3", patientId: "patient-3" });
      result.current.setJustificationText("Comprovante anexado");
      result.current.setFile(new File(["x"], "comprovante.pdf"));
    });

    await act(async () => result.current.handleJustifyAbsence());

    expect(result.current.isSubmittingJustification).toBe(false);
    expect(justifyAbsence).not.toHaveBeenCalled();
    expect(toast.error).toHaveBeenCalledWith("Upload recusado");
    expect(reloadMock).not.toHaveBeenCalled();
    consoleError.mockRestore();
  });
});
