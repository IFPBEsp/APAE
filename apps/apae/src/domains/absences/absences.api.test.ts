import { beforeEach, describe, expect, it, vi } from "vitest";
import { ABSENCE_DOCUMENT_CATEGORY, ABSENCE_DOCUMENT_TYPE } from "./absences.constants";
import { bffFetch, bffFetchJson } from "@/lib/bff-client";

vi.mock("@/lib/bff-client", () => ({
  bffFetch: vi.fn(),
  bffFetchJson: vi.fn(),
}));

import { justifyAbsence, registerAbsence, uploadJustificationDocument } from "./absences.api";

describe("API de faltas", () => {
  beforeEach(() => vi.clearAllMocks());

  it("registra uma falta com POST", async () => {
    const dto = {
      generatedAppointmentId: "appointment-1",
      absenceDate: "2026-12-01",
      isJustified: false,
      justification: "Sem justificativa",
      justificationDocumentId: null,
    };
    vi.mocked(bffFetchJson).mockResolvedValueOnce({ id: "absence-1" });

    await registerAbsence(dto);

    expect(bffFetchJson).toHaveBeenCalledWith("/apae-geral/api/absences", {
      method: "POST",
      body: JSON.stringify(dto),
    });
  });

  it("envia justificativa e documento com PATCH", async () => {
    vi.mocked(bffFetchJson).mockResolvedValueOnce({ id: "absence-1" });

    await justifyAbsence("absence-1", "Consulta médica", "document-1");

    expect(bffFetchJson).toHaveBeenCalledWith(
      "/apae-geral/api/absences/absence-1/justify",
      {
        method: "PATCH",
        body: JSON.stringify({
          justification: "Consulta médica",
          justificationDocumentId: "document-1",
        }),
      },
    );
  });

  it("envia arquivo e metadados e retorna o nome do documento", async () => {
    vi.mocked(bffFetch).mockResolvedValueOnce({
      ok: true,
      json: vi.fn().mockResolvedValue({ name: "document-1.pdf" }),
    } as unknown as Response);
    const file = new File(["conteúdo"], "comprovante.pdf", { type: "application/pdf" });

    await expect(uploadJustificationDocument("patient-1", file)).resolves.toBe("document-1.pdf");

    expect(bffFetch).toHaveBeenCalledWith(
      "/apae-geral/api/patients/patient-1/documents",
      expect.objectContaining({ method: "POST", body: expect.any(FormData) }),
    );
    const formData = vi.mocked(bffFetch).mock.calls[0][1]?.body as FormData;
    expect(formData.get("file")).toBe(file);
    expect(formData.get("category")).toBe(ABSENCE_DOCUMENT_CATEGORY);
    expect(formData.get("type")).toBe(ABSENCE_DOCUMENT_TYPE);
    expect(formData.get("year")).toBe(String(new Date().getFullYear()));
  });

  it("propaga a mensagem retornada quando o upload falha", async () => {
    vi.mocked(bffFetch).mockResolvedValueOnce({
      ok: false,
      json: vi.fn().mockResolvedValue({ message: "Upload recusado" }),
    } as unknown as Response);

    await expect(
      uploadJustificationDocument("patient-1", new File(["x"], "arquivo.pdf")),
    ).rejects.toThrow("Upload recusado");
  });
});
