import { describe, expect, it } from "vitest";
import { buildAbsencePayload } from "./absences.utils";

describe("buildAbsencePayload", () => {
  const base = {
    generatedAppointmentId: "appointment-1",
    absenceDate: "2026-12-01",
  };

  it("monta falta justificada com texto e documento", () => {
    expect(
      buildAbsencePayload({
        ...base,
        data: { hasJustification: "yes", justificationText: "Consulta médica" },
        documentId: "document-1",
      }),
    ).toEqual({
      ...base,
      isJustified: true,
      justification: "Consulta médica",
      justificationDocumentId: "document-1",
    });
  });

  it("monta falta sem justificativa mesmo que haja um texto informado", () => {
    expect(
      buildAbsencePayload({
        ...base,
        data: { hasJustification: "no", justificationText: "Ignorado" },
        documentId: null,
      }),
    ).toEqual({
      ...base,
      isJustified: false,
      justification: "Sem justificativa",
      justificationDocumentId: null,
    });
  });
});
