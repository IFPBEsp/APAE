import { act, renderHook, waitFor } from "@testing-library/react";
import { toast } from "react-toastify";
import { beforeEach, describe, expect, it, vi } from "vitest";
import type { DocumentWithUrl } from "@/domains/documents/documents.types";
import {
  getProfessionalDocuments,
  removeProfessionalDocument,
} from "@/domains/professional/professional.api";
import { useProfessionalDocuments } from "./use-professional-documents";

vi.mock("@/domains/professional/professional.api", () => ({
  getProfessionalDocuments: vi.fn(),
  removeProfessionalDocument: vi.fn(),
}));

vi.mock("react-toastify", () => ({
  toast: { error: vi.fn() },
}));

const curriculum: DocumentWithUrl = {
  id: "document-1",
  name: "curriculo.pdf",
  category: "PROFESSIONAL",
  type: "CURRICULUM",
  owner: "professional-1",
  year: 2026,
  url: "/curriculo.pdf",
};

describe("useProfessionalDocuments", () => {
  beforeEach(() => {
    vi.resetAllMocks();
  });

  it("carrega a lista e os grupos com a mesma requisição e atualiza após envio e remoção", async () => {
    const attachment = { ...curriculum, id: "document-2", type: "ATTACHMENTANY" };
    vi.mocked(getProfessionalDocuments)
      .mockResolvedValueOnce([curriculum])
      .mockResolvedValueOnce([curriculum, attachment])
      .mockResolvedValueOnce([attachment]);

    const { result } = renderHook(() => useProfessionalDocuments(curriculum.owner));

    await waitFor(() => expect(result.current.loading).toBe(false));
    expect(result.current.documents).toEqual([curriculum]);
    expect(result.current.groupedDocs.curriculum).toEqual(curriculum);
    expect(getProfessionalDocuments).toHaveBeenCalledTimes(1);

    await act(() => result.current.refreshDocuments());
    expect(result.current.groupedDocs.attachments).toEqual([attachment]);

    act(() => result.current.openRemoveModal(curriculum));
    await act(() => result.current.confirmRemove());
    expect(removeProfessionalDocument).toHaveBeenCalledWith(curriculum.owner, curriculum.id);
    expect(getProfessionalDocuments).toHaveBeenCalledTimes(3);
    expect(result.current.documents).toEqual([attachment]);
    expect(result.current.removeModalOpen).toBe(false);
  });

  it("exibe o erro de remoção e mantém o documento e o modal", async () => {
    vi.mocked(getProfessionalDocuments).mockResolvedValueOnce([curriculum]);
    vi.mocked(removeProfessionalDocument).mockRejectedValueOnce(new Error("Falha na remoção"));

    const { result } = renderHook(() => useProfessionalDocuments(curriculum.owner));

    await waitFor(() => expect(result.current.loading).toBe(false));
    act(() => result.current.openRemoveModal(curriculum));
    await act(() => result.current.confirmRemove());

    expect(toast.error).toHaveBeenCalledWith("Falha na remoção");
    expect(result.current.documents).toEqual([curriculum]);
    expect(result.current.removeModalOpen).toBe(true);
    expect(result.current.isConfirmBusy).toBe(false);
    expect(getProfessionalDocuments).toHaveBeenCalledTimes(1);
  });

  it("descarta a resposta pendente ao trocar de profissional", async () => {
    const firstRequest = Promise.withResolvers<DocumentWithUrl[]>();
    vi.mocked(getProfessionalDocuments)
      .mockReturnValueOnce(firstRequest.promise)
      .mockResolvedValueOnce([]);

    const { result, rerender } = renderHook(
      ({ id }) => useProfessionalDocuments(id),
      { initialProps: { id: curriculum.owner } },
    );

    rerender({ id: "professional-2" });
    await waitFor(() => expect(result.current.loading).toBe(false));
    await act(async () => firstRequest.resolve([curriculum]));

    expect(getProfessionalDocuments).toHaveBeenLastCalledWith("professional-2");
    expect(result.current.documents).toEqual([]);
  });
});
