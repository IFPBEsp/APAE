import { act, renderHook } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { buildPatientPayload } from "@/domains/patients/shared/patient.utils";
import { editDraftKey, registerDraftKey } from "@/domains/patients/utils/draft-storage";
import { initialState } from "./reducer";
import type { MembersRegisterState } from "./types";
import { useRegisterSubmission } from "./useRegisterSubmission";
import { bffFetch } from "@/lib/bff-client";

vi.mock("@/lib/bff-client", () => ({
  bffFetch: vi.fn(),
}));

beforeEach(() => {
  vi.useFakeTimers({ toFake: ["Date"] });
  vi.setSystemTime(new Date(2026, 1, 3));
  localStorage.clear();
  vi.mocked(bffFetch).mockReset();
  vi.mocked(bffFetch).mockResolvedValue(new Response("{}", { status: 400 }));
});

afterEach(() => {
  vi.useRealTimers();
  localStorage.clear();
});

describe("useRegisterSubmission birth certificate upload", () => {
  it("sends an attached birth certificate with the expected multipart field", async () => {
    const file = new File(["cópia"], "certidao.pdf", {
      type: "application/pdf",
    });
    const state: MembersRegisterState = {
      ...initialState,
      personal: {
        ...initialState.personal,
        birth: { ...initialState.personal.birth, file },
      },
    };
    const { result } = renderHook(() =>
      useRegisterSubmission(state, "patient-draft"),
    );

    await act(async () => {
      await result.current();
    });

    const requestBody = vi.mocked(bffFetch).mock.calls[0][1]?.body as FormData;
    expect(requestBody.get("birth_certificate")).toBe(file);
  });

  it("does not add the optional field when no file was selected", async () => {
    const { result } = renderHook(() =>
      useRegisterSubmission(initialState, "patient-draft"),
    );

    await act(async () => {
      await result.current();
    });

    const requestBody = vi.mocked(bffFetch).mock.calls[0][1]?.body as FormData;
    expect(requestBody.has("birth_certificate")).toBe(false);
  });
});

describe("useRegisterSubmission proof of address upload", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    localStorage.clear();
    vi.mocked(bffFetch).mockResolvedValue({
      ok: false,
      status: 400,
      json: async () => ({}),
    } as Response);
  });

  it("sends an attached proof of address with the expected multipart field", async () => {
    const file = new File(["comprovante"], "comprovante.pdf", {
      type: "application/pdf",
    });
    const state: MembersRegisterState = {
      ...initialState,
      address: { ...initialState.address, proofOfAddress: file },
    };
    const { result } = renderHook(() =>
      useRegisterSubmission(state, "patient-draft"),
    );

    await act(async () => {
      await result.current();
    });

    const requestBody = vi.mocked(bffFetch).mock.calls[0][1]?.body as FormData;
    expect(requestBody.get("proof_of_address")).toBe(file);
  });

  it("does not add the proof of address field when no file was selected", async () => {
    const { result } = renderHook(() =>
      useRegisterSubmission(initialState, "patient-draft"),
    );

    await act(async () => {
      await result.current();
    });

    const requestBody = vi.mocked(bffFetch).mock.calls[0][1]?.body as FormData;
    expect(requestBody.has("proof_of_address")).toBe(false);
  });
});

describe("useRegisterSubmission rg upload", () => {
  it("sends an attached rg copy with the expected multipart field", async () => {
    const file = new File(["cópia"], "rg.pdf", {
      type: "application/pdf",
    });
    const state: MembersRegisterState = {
      ...initialState,
      personal: {
        ...initialState.personal,
        rg: { ...initialState.personal.rg, file },
      },
    };
    const { result } = renderHook(() =>
      useRegisterSubmission(state, "patient-draft"),
    );

    await act(async () => {
      await result.current();
    });

    const requestBody = vi.mocked(bffFetch).mock.calls[0][1]?.body as FormData;
    expect(requestBody.get("rg")).toBe(file);
  });

  it("does not add the rg field when no file was selected", async () => {
    const { result } = renderHook(() =>
      useRegisterSubmission(initialState, "patient-draft"),
    );

    await act(async () => {
      await result.current();
    });

    const requestBody = vi.mocked(bffFetch).mock.calls[0][1]?.body as FormData;
    expect(requestBody.has("rg")).toBe(false);
  });
});

describe("useRegisterSubmission CPF copy upload", () => {
  it("sends an attached CPF copy with the 'cpf' multipart field alongside patient JSON", async () => {
    const cpfFile = new File(["cópia"], "cpf.pdf", {
      type: "application/pdf",
    });
    const state: MembersRegisterState = {
      ...initialState,
      personal: {
        ...initialState.personal,
        cpf: "529.982.247-25",
        cpfFile,
      },
    };
    const { result } = renderHook(() =>
      useRegisterSubmission(state, "patient-draft"),
    );

    await act(async () => {
      await result.current();
    });

    const requestBody = vi.mocked(bffFetch).mock.calls[0][1]?.body as FormData;
    expect(requestBody.get("cpf")).toBe(cpfFile);

    const patientBlob = requestBody.get("patient") as Blob;
    expect(patientBlob).toBeInstanceOf(Blob);
  });

  it("does not add the 'cpf' multipart field when no CPF file was selected", async () => {
    const { result } = renderHook(() =>
      useRegisterSubmission(initialState, "patient-draft"),
    );

    await act(async () => {
      await result.current();
    });

    const requestBody = vi.mocked(bffFetch).mock.calls[0][1]?.body as FormData;
    expect(requestBody.has("cpf")).toBe(false);
  });
});

describe("useRegisterSubmission", () => {
  const patientId = "42";
  const draft = JSON.stringify({ ownerId: "test-user", data: { step: "profile" } });
  const state: MembersRegisterState = {
    ...initialState,
    personal: {
      ...initialState.personal,
      name: "Paciente de teste",
      birth: { ...initialState.personal.birth, date: new Date(2010, 0, 2) },
      rg: { number: "1234567", issuing: { body: "SSP/PB", date: new Date(2020, 0, 2) } },
    },
  };

  it("envia POST multipart e remove o rascunho quando o cadastro tem sucesso", async () => {
    const key = registerDraftKey();
    localStorage.setItem(key, draft);
    vi.mocked(bffFetch).mockResolvedValueOnce(
      new Response(JSON.stringify({ id: patientId }), { status: 201 }),
    );
    const photo = new File(["foto"], "foto.png");
    const report = new File(["laudo"], "laudo.pdf");
    const stateWithFiles: MembersRegisterState = {
      ...state,
      profile: { ...state.profile, photo },
      additionals: {
        ...state.additionals,
        disability: { ...state.additionals.disability, report },
      },
    };
    const { result } = renderHook(() => useRegisterSubmission(stateWithFiles, key));

    await act(async () => {
      await expect(result.current()).resolves.toEqual({ status: 201, data: { id: patientId } });
    });

    expect(bffFetch).toHaveBeenCalledTimes(1);
    expect(bffFetch).toHaveBeenCalledWith("/apae-geral/api/patients", {
      method: "POST",
      body: expect.any(FormData),
    });
    const body = vi.mocked(bffFetch).mock.calls[0][1]?.body as FormData;
    expect(body.get("patient")).toHaveProperty("type", "application/json");
    expect(body.get("photo")).toBe(photo);
    expect(body.get("reports")).toBe(report);
    expect(localStorage.getItem(key)).toBeNull();
  });

  it("envia PUT com JSON ao endereço do paciente e remove o rascunho quando a edição tem sucesso", async () => {
    const key = editDraftKey(patientId);
    localStorage.setItem(key, draft);
    vi.mocked(bffFetch).mockResolvedValueOnce(new Response(null, { status: 204 }));
    const { result } = renderHook(() => useRegisterSubmission(state, key));

    await act(async () => {
      await expect(result.current(patientId)).resolves.toEqual({ status: 204, data: {} });
    });

    expect(bffFetch).toHaveBeenCalledTimes(1);
    expect(bffFetch).toHaveBeenCalledWith(`/apae-geral/api/patients/${patientId}`, {
      method: "PUT",
      body: JSON.stringify(buildPatientPayload(state)),
    });
    expect(localStorage.getItem(key)).toBeNull();
  });

  it.each([
    { flow: "cadastro", id: undefined, key: registerDraftKey() },
    { flow: "edição", id: patientId, key: editDraftKey(patientId) },
  ])("mantém o rascunho quando o $flow recebe erro HTTP", async ({ id, key }) => {
    localStorage.setItem(key, draft);
    const data = { message: "CPF já cadastrado" };
    vi.mocked(bffFetch).mockResolvedValueOnce(
      new Response(JSON.stringify(data), { status: 409 }),
    );
    const { result } = renderHook(() => useRegisterSubmission(state, key));

    await act(async () => {
      await expect(result.current(id)).resolves.toEqual({ status: 409, data });
    });

    expect(localStorage.getItem(key)).toBe(draft);
  });
});
