import { beforeEach, describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { useReducer } from "react";
import MembersRegisterProfilePage from "./page";
import {
  initialState,
  membersRegisterReducer,
} from "@/domains/patients/hooks/register-context/reducer";
import type {
  MembersRegisterContextData,
  MembersRegisterState,
} from "@/domains/patients/hooks/register-context/types";

const {
  contextRef,
  routerPushMock,
  registerMock,
  bffFetchMock,
  bffFetchJsonMock,
  toastSuccessMock,
  toastErrorMock,
} = vi.hoisted(() => ({
  contextRef: { current: null as MembersRegisterContextData | null },
  routerPushMock: vi.fn(),
  registerMock: vi.fn(),
  bffFetchMock: vi.fn(),
  bffFetchJsonMock: vi.fn(),
  toastSuccessMock: vi.fn(),
  toastErrorMock: vi.fn(),
}));

if (typeof globalThis.ResizeObserver === "undefined") {
  globalThis.ResizeObserver = class {
    observe() {}
    unobserve() {}
    disconnect() {}
  } as unknown as typeof ResizeObserver;
}

vi.mock("next/navigation", () => ({
  useRouter: () => ({ push: routerPushMock, back: vi.fn() }),
  usePathname: () => "/patients/123/edit/profile",
  useParams: () => ({ id: "123" }),
}));

vi.mock("@/lib/bff-client", () => ({
  bffFetch: bffFetchMock,
  bffFetchJson: bffFetchJsonMock,
}));

vi.mock("react-toastify", () => ({
  toast: {
    success: toastSuccessMock,
    error: toastErrorMock,
    warning: vi.fn(),
  },
}));

vi.mock(
  "@/domains/patients/hooks/use-members-register-context",
  async (importOriginal) => ({
    ...(await importOriginal<
      typeof import("@/domains/patients/hooks/use-members-register-context")
    >()),
    useMembersRegisterContext: () => contextRef.current,
  }),
);

function Harness({ initial }: { initial: MembersRegisterState }) {
  const [state, dispatch] = useReducer(membersRegisterReducer, initial);

  contextRef.current = {
    state,
    setters: {
      setPersonalData: (data) =>
        dispatch({ type: "SET_PERSONAL_DATA", payload: data }),
      setKinshipsData: (data) =>
        dispatch({ type: "SET_KINSHIPS_DATA", payload: data }),
      setAddressData: (data) =>
        dispatch({ type: "SET_ADDRESS_DATA", payload: data }),
      setAdditionalsData: (data) =>
        dispatch({ type: "SET_ADDITIONALS_DATA", payload: data }),
      setGuardianData: (data) =>
        dispatch({ type: "SET_GUARDIAN_DATA", payload: data }),
      setProfileData: (data) =>
        dispatch({ type: "SET_PROFILE_DATA", payload: data }),
      setStep: (step) => dispatch({ type: "SET_STEP", payload: step }),
      loadAllData: (data) => dispatch({ type: "LOAD_ALL_DATA", payload: data }),
    },
    register: registerMock,
  };

  return <MembersRegisterProfilePage />;
}

describe("MembersRegisterProfilePage - salvamento de documentos na edição (#1278)", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    contextRef.current = null;
    bffFetchJsonMock.mockResolvedValue({});
    registerMock.mockResolvedValue({ status: 200, data: {} });
  });

  it("não chama endpoints de documentos quando nenhum arquivo foi selecionado na edição", async () => {
    render(<Harness initial={initialState} />);

    fireEvent.click(screen.getByRole("button", { name: "Salvar Alterações" }));

    await waitFor(() => {
      expect(registerMock).toHaveBeenCalledWith("123");
      expect(toastSuccessMock).toHaveBeenCalledWith(
        "Paciente atualizado com sucesso!",
      );
      expect(routerPushMock).toHaveBeenCalledWith("/patients/123");
    });

    expect(bffFetchMock).not.toHaveBeenCalled();
    expect(toastErrorMock).not.toHaveBeenCalled();
  });

  it("dispara PATCH para documento existente e POST para documento novo após PUT bem-sucedido", async () => {
    bffFetchMock.mockResolvedValue({ ok: true });

    const cpfFile = new File(["cpf"], "cpf.pdf", { type: "application/pdf" });
    const rgFile = new File(["rg"], "rg.pdf", { type: "application/pdf" });

    const initial: MembersRegisterState = {
      ...initialState,
      personal: {
        ...initialState.personal,
        cpfFile,
        rg: {
          ...initialState.personal.rg,
          file: rgFile,
        },
      },
      existingPersonalDocuments: {
        CPF: {
          id: "doc-cpf-1",
          name: "cpf-antigo.pdf",
          category: "PERSONAL",
          type: "CPF",
          owner: "123",
          year: 2025,
          url: "https://example.com/cpf-antigo.pdf",
        },
      },
    };

    render(<Harness initial={initial} />);

    fireEvent.click(screen.getByRole("button", { name: "Salvar Alterações" }));

    await waitFor(() => {
      expect(toastSuccessMock).toHaveBeenCalledWith(
        "Paciente atualizado com sucesso!",
      );
      expect(routerPushMock).toHaveBeenCalledWith("/patients/123");
    });

    expect(bffFetchMock).toHaveBeenCalledTimes(2);

    const [firstUrl, firstOptions] = bffFetchMock.mock.calls[0];
    expect(firstUrl).toBe("/apae-geral/api/patients/123/documents/doc-cpf-1");
    expect(firstOptions.method).toBe("PATCH");
    expect(firstOptions.body.get("file")).toBe(cpfFile);

    const [secondUrl, secondOptions] = bffFetchMock.mock.calls[1];
    expect(secondUrl).toBe("/apae-geral/api/patients/123/documents");
    expect(secondOptions.method).toBe("POST");
    expect(secondOptions.body.get("file")).toBe(rgFile);
    expect(secondOptions.body.get("category")).toBe("PERSONAL");
    expect(secondOptions.body.get("type")).toBe("RG");
  });

  it("exibe toast.error e não redireciona quando o envio de documento falha após o PUT", async () => {
    bffFetchMock.mockResolvedValue({
      ok: false,
      json: async () => ({ message: "Falha ao salvar documento" }),
    });

    const rgFile = new File(["rg"], "rg.pdf", { type: "application/pdf" });
    const initial: MembersRegisterState = {
      ...initialState,
      personal: {
        ...initialState.personal,
        rg: {
          ...initialState.personal.rg,
          file: rgFile,
        },
      },
      existingPersonalDocuments: {},
    };

    render(<Harness initial={initial} />);

    fireEvent.click(screen.getByRole("button", { name: "Salvar Alterações" }));

    await waitFor(() => {
      expect(toastErrorMock).toHaveBeenCalledWith("Falha ao salvar documento");
    });

    expect(toastSuccessMock).not.toHaveBeenCalled();
    expect(routerPushMock).not.toHaveBeenCalled();
  });
});
