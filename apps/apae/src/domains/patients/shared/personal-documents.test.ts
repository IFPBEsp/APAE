import { beforeEach, describe, expect, it, vi } from "vitest";
import type { DocumentWithUrl } from "@/domains/documents/documents.types";
import { initialState } from "@/domains/patients/hooks/register-context/reducer";
import {
  indexPersonalDocumentsByType,
  syncPatientPersonalDocuments,
} from "./personal-documents";

const { bffFetchMock, bffFetchJsonMock } = vi.hoisted(() => ({
  bffFetchMock: vi.fn(),
  bffFetchJsonMock: vi.fn(),
}));

vi.mock("@/lib/bff-client", () => ({
  bffFetch: bffFetchMock,
  bffFetchJson: bffFetchJsonMock,
}));

function makeDoc(
  overrides: Partial<DocumentWithUrl> & Pick<DocumentWithUrl, "id" | "type">,
): DocumentWithUrl {
  return {
    name: `${overrides.type.toLowerCase()}.pdf`,
    category: "PERSONAL",
    owner: "patient-1",
    year: 2025,
    url: `https://example.com/${overrides.id}.pdf`,
    ...overrides,
  };
}

function makeFile(name: string) {
  return new File(["conteudo"], name, { type: "application/pdf" });
}

describe("personal-documents", () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  describe("indexPersonalDocumentsByType", () => {
    it("mapeia os 4 tipos suportados, ignora outros tipos e mantém o ano mais recente em duplicidade", () => {
      const docs: DocumentWithUrl[] = [
        makeDoc({ id: "cpf-old", type: "CPF", year: 2023 }),
        makeDoc({ id: "cpf-new", type: "CPF", year: 2025 }),
        makeDoc({ id: "cpf-mid", type: "CPF", year: 2024 }),
        makeDoc({ id: "rg-1", type: "RG", year: 2024 }),
        makeDoc({ id: "birth-1", type: "BIRTH_CERTIFICATE", year: 2022 }),
        makeDoc({ id: "proof-1", type: "PROOF_OF_ADDRESS", year: 2026 }),
        makeDoc({ id: "other-1", type: "MEDICAL_REPORT", year: 2026 }),
      ];

      const indexed = indexPersonalDocumentsByType(docs);

      expect(indexed.CPF?.id).toBe("cpf-new");
      expect(indexed.RG?.id).toBe("rg-1");
      expect(indexed.BIRTH_CERTIFICATE?.id).toBe("birth-1");
      expect(indexed.PROOF_OF_ADDRESS?.id).toBe("proof-1");
      expect(Object.keys(indexed)).toHaveLength(4);
    });
  });

  describe("syncPatientPersonalDocuments", () => {
    it("não faz chamadas bffFetch quando nenhum arquivo foi selecionado", async () => {
      const onUploaded = vi.fn();

      const result = await syncPatientPersonalDocuments({
        patientId: "123",
        personal: initialState.personal,
        address: initialState.address,
        existingDocuments: {},
        onUploaded,
      });

      expect(result).toEqual({ ok: true });
      expect(bffFetchMock).not.toHaveBeenCalled();
      expect(onUploaded).not.toHaveBeenCalled();
    });

    it("envia POST com file, category='PERSONAL' e type correto quando não há documento existente", async () => {
      bffFetchMock.mockResolvedValue({ ok: true });
      const onUploaded = vi.fn();
      const rgFile = makeFile("rg.pdf");

      const result = await syncPatientPersonalDocuments({
        patientId: "123",
        personal: {
          ...initialState.personal,
          rg: { ...initialState.personal.rg, file: rgFile },
        },
        address: initialState.address,
        existingDocuments: {},
        onUploaded,
      });

      expect(result).toEqual({ ok: true });
      expect(bffFetchMock).toHaveBeenCalledTimes(1);

      const [url, options] = bffFetchMock.mock.calls[0];
      expect(url).toBe("/apae-geral/api/patients/123/documents");
      expect(options.method).toBe("POST");
      expect(options.body).toBeInstanceOf(FormData);
      expect(options.body.get("file")).toBe(rgFile);
      expect(options.body.get("category")).toBe("PERSONAL");
      expect(options.body.get("type")).toBe("RG");
      expect(onUploaded).toHaveBeenCalledWith("RG");
    });

    it("envia PATCH com file quando já existe documento daquele tipo", async () => {
      bffFetchMock.mockResolvedValue({ ok: true });
      const onUploaded = vi.fn();
      const cpfFile = makeFile("cpf-novo.pdf");

      const result = await syncPatientPersonalDocuments({
        patientId: "123",
        personal: {
          ...initialState.personal,
          cpfFile,
        },
        address: initialState.address,
        existingDocuments: {
          CPF: makeDoc({ id: "doc-cpf-1", type: "CPF" }),
        },
        onUploaded,
      });

      expect(result).toEqual({ ok: true });
      expect(bffFetchMock).toHaveBeenCalledTimes(1);

      const [url, options] = bffFetchMock.mock.calls[0];
      expect(url).toBe("/apae-geral/api/patients/123/documents/doc-cpf-1");
      expect(options.method).toBe("PATCH");
      expect(options.body).toBeInstanceOf(FormData);
      expect(options.body.get("file")).toBe(cpfFile);
      expect(options.body.get("category")).toBeNull();
      expect(options.body.get("type")).toBeNull();
      expect(onUploaded).toHaveBeenCalledWith("CPF");
    });

    it("usa PATCH para documento existente e POST para documento novo na mesma submissão", async () => {
      bffFetchMock.mockResolvedValue({ ok: true });
      const onUploaded = vi.fn();
      const cpfFile = makeFile("cpf.pdf");
      const rgFile = makeFile("rg.pdf");

      const result = await syncPatientPersonalDocuments({
        patientId: "123",
        personal: {
          ...initialState.personal,
          cpfFile,
          rg: { ...initialState.personal.rg, file: rgFile },
        },
        address: initialState.address,
        existingDocuments: {
          CPF: makeDoc({ id: "doc-cpf-99", type: "CPF" }),
        },
        onUploaded,
      });

      expect(result).toEqual({ ok: true });
      expect(bffFetchMock).toHaveBeenCalledTimes(2);

      const [firstUrl, firstOptions] = bffFetchMock.mock.calls[0];
      expect(firstUrl).toBe("/apae-geral/api/patients/123/documents/doc-cpf-99");
      expect(firstOptions.method).toBe("PATCH");
      expect(firstOptions.body.get("file")).toBe(cpfFile);

      const [secondUrl, secondOptions] = bffFetchMock.mock.calls[1];
      expect(secondUrl).toBe("/apae-geral/api/patients/123/documents");
      expect(secondOptions.method).toBe("POST");
      expect(secondOptions.body.get("file")).toBe(rgFile);
      expect(secondOptions.body.get("category")).toBe("PERSONAL");
      expect(secondOptions.body.get("type")).toBe("RG");

      expect(onUploaded).toHaveBeenNthCalledWith(1, "CPF");
      expect(onUploaded).toHaveBeenNthCalledWith(2, "RG");
    });

    it("interrompe imediatamente na primeira falha HTTP e aciona onUploaded apenas para os enviados antes da falha", async () => {
      bffFetchMock
        .mockResolvedValueOnce({ ok: true })
        .mockResolvedValueOnce({
          ok: false,
          json: async () => ({ message: "Arquivo corrompido" }),
        });

      const onUploaded = vi.fn();
      const cpfFile = makeFile("cpf.pdf");
      const rgFile = makeFile("rg.pdf");
      const proofFile = makeFile("comprovante.pdf");

      const result = await syncPatientPersonalDocuments({
        patientId: "123",
        personal: {
          ...initialState.personal,
          cpfFile,
          rg: { ...initialState.personal.rg, file: rgFile },
        },
        address: {
          ...initialState.address,
          proofOfAddress: proofFile,
        },
        existingDocuments: {},
        onUploaded,
      });

      expect(result).toEqual({
        ok: false,
        errorMessage: "Arquivo corrompido",
      });
      expect(bffFetchMock).toHaveBeenCalledTimes(2);
      expect(onUploaded).toHaveBeenCalledTimes(1);
      expect(onUploaded).toHaveBeenCalledWith("CPF");
    });

    it("usa mensagem de fallback quando a resposta HTTP de erro não traz mensagem legível", async () => {
      bffFetchMock.mockResolvedValueOnce({
        ok: false,
        json: async () => ({}),
      });

      const result = await syncPatientPersonalDocuments({
        patientId: "123",
        personal: {
          ...initialState.personal,
          birth: {
            ...initialState.personal.birth,
            file: makeFile("certidao.pdf"),
          },
        },
        address: initialState.address,
        existingDocuments: {},
      });

      expect(result).toEqual({
        ok: false,
        errorMessage: "Erro ao enviar cópia da certidão de nascimento.",
      });
    });

    it("trata exceção de rede retornando { ok: false, errorMessage }", async () => {
      bffFetchMock.mockRejectedValueOnce(new Error("Network error"));
      const onUploaded = vi.fn();

      const result = await syncPatientPersonalDocuments({
        patientId: "123",
        personal: initialState.personal,
        address: {
          ...initialState.address,
          proofOfAddress: makeFile("comprovante.pdf"),
        },
        existingDocuments: {},
        onUploaded,
      });

      expect(result).toEqual({
        ok: false,
        errorMessage: "Erro ao enviar comprovante de residência.",
      });
      expect(onUploaded).not.toHaveBeenCalled();
    });
  });
});
