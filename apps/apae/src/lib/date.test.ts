import { describe, expect, it } from "vitest";
import {
  calculateAge,
  formatCivilDateDisplayValue,
  parseCivilDate,
  serializeCivilDate,
} from "./date";

describe("calculateAge (#1162)", () => {
  describe("véspera e dia do aniversário", () => {
    it("retorna 24 anos na véspera (02/11/2026) e 25 anos no dia do aniversário (03/11/2026) para nascido em 03/11/2001", () => {
      expect(calculateAge("2001-11-03", "2026-11-02")).toBe("24 anos");
      expect(calculateAge("2001-11-03", "2026-11-03")).toBe("25 anos");
      expect(calculateAge("03/11/2001", "02/11/2026")).toBe("24 anos");
      expect(calculateAge("03/11/2001", "03/11/2026")).toBe("25 anos");
    });

    it("considera mês anterior e mês posterior ao aniversário", () => {
      expect(calculateAge("2001-11-03", "2026-10-31")).toBe("24 anos");
      expect(calculateAge("2001-11-03", "2026-12-01")).toBe("25 anos");
    });
  });

  describe("singular ('1 ano') e menores de 1 ano ('0 anos')", () => {
    it("retorna '0 anos' para menores de 1 ano (inclusive na véspera de completar 1 ano)", () => {
      expect(calculateAge("2025-11-03", "2025-11-03")).toBe("0 anos");
      expect(calculateAge("2025-11-03", "2026-05-10")).toBe("0 anos");
      expect(calculateAge("2025-11-03", "2026-11-02")).toBe("0 anos");
    });

    it("retorna '1 ano' no singular exatamente ao completar 1 ano e até a véspera de 2 anos", () => {
      expect(calculateAge("2025-11-03", "2026-11-03")).toBe("1 ano");
      expect(calculateAge("2025-11-03", "2027-11-02")).toBe("1 ano");
      expect(calculateAge("2025-11-03", "2027-11-03")).toBe("2 anos");
    });
  });

  describe("nascimento em 29/02 (ano bissexto)", () => {
    it("em ano não bissexto, mantém a idade anterior em 28/02 e incrementa em 01/03", () => {
      expect(calculateAge("2004-02-29", "2025-02-28")).toBe("20 anos");
      expect(calculateAge("2004-02-29", "2025-03-01")).toBe("21 anos");
    });

    it("em ano bissexto, mantém a idade anterior em 28/02 e incrementa em 29/02", () => {
      expect(calculateAge("2004-02-29", "2024-02-28")).toBe("19 anos");
      expect(calculateAge("2004-02-29", "2024-02-29")).toBe("20 anos");
    });
  });

  describe("data de nascimento ausente ou inválida", () => {
    it("retorna null quando a data de nascimento é vazia, null, undefined ou inválida", () => {
      expect(calculateAge(null)).toBeNull();
      expect(calculateAge(undefined)).toBeNull();
      expect(calculateAge("")).toBeNull();
      expect(calculateAge("data-invalida")).toBeNull();
    });
  });
});

describe("Datas de cadastro (#1111)", () => {
  const ymd = (d: Date | null) =>
    d && [d.getFullYear(), d.getMonth() + 1, d.getDate()];

  describe("parseCivilDate", () => {
    it("converte yyyy-MM-dd", () => {
      const r = parseCivilDate("2024-05-10");
      expect(r).toBeInstanceOf(Date);
      expect(ymd(r)).toEqual([2024, 5, 10]);
    });

    it("converte dd/MM/yyyy", () => {
      expect(ymd(parseCivilDate("10/05/2024"))).toEqual([2024, 5, 10]);
    });

    it("converte objeto Date descartando o horário", () => {
      const r = parseCivilDate(new Date(2024, 4, 10, 23, 59, 59));
      expect(ymd(r)).toEqual([2024, 5, 10]);
      expect(r?.getHours()).toBe(0);
    });

    it("converte texto ISO com horário usando apenas a data civil", () => {
      expect(ymd(parseCivilDate("2024-05-10T23:30:00.000Z"))).toEqual([2024, 5, 10]);
      expect(ymd(parseCivilDate("2024-05-10T00:00:00"))).toEqual([2024, 5, 10]);
    });

    it("retorna null para vazio, null, undefined, formato desconhecido e Date inválido", () => {
      expect(parseCivilDate("")).toBeNull();
      expect(parseCivilDate(null)).toBeNull();
      expect(parseCivilDate(undefined)).toBeNull();
      expect(parseCivilDate("10-05-2024")).toBeNull();
      expect(parseCivilDate("texto")).toBeNull();
      expect(parseCivilDate(new Date("invalid"))).toBeNull();
    });

    it("aceita 29/02 em ano bissexto", () => {
      expect(ymd(parseCivilDate("2024-02-29"))).toEqual([2024, 2, 29]);
      expect(ymd(parseCivilDate("29/02/2024"))).toEqual([2024, 2, 29]);
    });

    it("trata viradas de mês e ano", () => {
      expect(ymd(parseCivilDate("2024-01-31"))).toEqual([2024, 1, 31]);
      expect(ymd(parseCivilDate("2024-12-31"))).toEqual([2024, 12, 31]);
      expect(ymd(parseCivilDate("01/01/2025"))).toEqual([2025, 1, 1]);
    });
  });

  describe("formatCivilDateDisplayValue", () => {
    it("formata como dd/MM/yyyy a partir de todos os formatos", () => {
      expect(formatCivilDateDisplayValue("2024-05-10")).toBe("10/05/2024");
      expect(formatCivilDateDisplayValue("10/05/2024")).toBe("10/05/2024");
      expect(formatCivilDateDisplayValue(new Date(2024, 4, 10))).toBe("10/05/2024");
      expect(formatCivilDateDisplayValue("2024-05-10T15:45:00")).toBe("10/05/2024");
    });

    it("retorna string vazia para valores inválidos", () => {
      expect(formatCivilDateDisplayValue("")).toBe("");
      expect(formatCivilDateDisplayValue(null)).toBe("");
      expect(formatCivilDateDisplayValue(undefined)).toBe("");
      expect(formatCivilDateDisplayValue("abc")).toBe("");
      expect(formatCivilDateDisplayValue(new Date("invalid"))).toBe("");
    });

    it("preserva 29/02 bissexto e viradas de mês/ano", () => {
      expect(formatCivilDateDisplayValue("2024-02-29")).toBe("29/02/2024");
      expect(formatCivilDateDisplayValue("2023-12-31")).toBe("31/12/2023");
      expect(formatCivilDateDisplayValue("2024-01-01")).toBe("01/01/2024");
    });
  });

  describe("serializeCivilDate", () => {
    it("serializa como yyyy-MM-dd a partir de todos os formatos", () => {
      expect(serializeCivilDate("2024-05-10")).toBe("2024-05-10");
      expect(serializeCivilDate("10/05/2024")).toBe("2024-05-10");
      expect(serializeCivilDate(new Date(2024, 4, 10))).toBe("2024-05-10");
      expect(serializeCivilDate("2024-05-10T15:45:00")).toBe("2024-05-10");
    });

    it("retorna null para valores inválidos", () => {
      expect(serializeCivilDate("")).toBeNull();
      expect(serializeCivilDate(null)).toBeNull();
      expect(serializeCivilDate(undefined)).toBeNull();
      expect(serializeCivilDate("abc")).toBeNull();
      expect(serializeCivilDate(new Date("invalid"))).toBeNull();
    });

    it("preserva 29/02 bissexto e viradas de mês/ano", () => {
      expect(serializeCivilDate("29/02/2024")).toBe("2024-02-29");
      expect(serializeCivilDate("31/12/2023")).toBe("2023-12-31");
      expect(serializeCivilDate(new Date(2025, 0, 1))).toBe("2025-01-01");
    });

    it("retorna a mesma data independentemente do fuso horário", () => {
      const originalTZ = process.env.TZ;
      try {
        for (const tz of [
          "UTC",
          "America/Sao_Paulo",
          "Pacific/Kiritimati",
          "Pacific/Pago_Pago",
          "Asia/Tokyo",
        ]) {
          process.env.TZ = tz;
          expect(serializeCivilDate("2024-05-10")).toBe("2024-05-10");
          expect(serializeCivilDate("10/05/2024")).toBe("2024-05-10");
          expect(serializeCivilDate("2024-05-10T23:30:00")).toBe("2024-05-10");
          expect(serializeCivilDate(new Date(2024, 1, 29, 23, 59))).toBe("2024-02-29");
        }
      } finally {
        if (originalTZ === undefined) delete process.env.TZ;
        else process.env.TZ = originalTZ;
      }
    });
  });
});
