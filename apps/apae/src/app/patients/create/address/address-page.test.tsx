import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, waitFor } from "@testing-library/react";
import { useReducer } from "react";
import MembersRegisterAddressPage from "./page";
import {
  initialState,
  membersRegisterReducer,
} from "@/domains/patients/hooks/register-context/reducer";
import type {
  AddressData,
  MembersRegisterContextData,
  MembersRegisterState,
} from "@/domains/patients/hooks/register-context/types";

const { contextRef } = vi.hoisted(() => ({
  contextRef: { current: null as MembersRegisterContextData | null },
}));

if (typeof globalThis.ResizeObserver === "undefined") {
  globalThis.ResizeObserver = class {
    observe() {}
    unobserve() {}
    disconnect() {}
  } as unknown as typeof ResizeObserver;
}

vi.mock("next/navigation", () => ({
  useRouter: () => ({ push: vi.fn(), back: vi.fn() }),
  usePathname: () => "/patients/create/address",
  useParams: () => ({}),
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

const guardianAddress: AddressData = {
  cep: "58135-000",
  state: "PB",
  city: "Esperança",
  neighborhood: "Centro",
  street: "Rua das Flores",
  number: "123",
  complement: "Casa",
  noNumber: false,
  district: "",
};

let latestState: MembersRegisterState;

function Harness({ initial }: { initial: MembersRegisterState }) {
  const [state, dispatch] = useReducer(membersRegisterReducer, initial);
  latestState = state;

  contextRef.current = {
    state,
    setters: {
      setPersonalData: vi.fn(),
      setKinshipsData: vi.fn(),
      setAddressData: (data) =>
        dispatch({ type: "SET_ADDRESS_DATA", payload: data }),
      setAdditionalsData: vi.fn(),
      setGuardianData: vi.fn(),
      setProfileData: vi.fn(),
      setStep: vi.fn(),
      loadAllData: vi.fn(),
    },
    register: vi.fn(),
  };

  return <MembersRegisterAddressPage />;
}

function buildState(
  address: Partial<AddressData> = {},
  residesWithPatient = true,
): MembersRegisterState {
  return {
    ...initialState,
    address: { ...initialState.address, ...address },
    guardian: {
      ...initialState.guardian,
      address: guardianAddress,
      residesWithPatient,
    },
  };
}

describe("MembersRegisterAddressPage - cópia do endereço do responsável", () => {
  beforeEach(() => {
    contextRef.current = null;
  });

  it("copia o endereço do responsável quando o endereço do paciente está vazio e 'reside junto' está marcado", async () => {
    render(<Harness initial={buildState()} />);

    await waitFor(() =>
      expect(screen.getByPlaceholderText("Adielson Assis Alves")).toHaveValue(
        "Rua das Flores",
      ),
    );
    expect(screen.getByPlaceholderText("Número")).toHaveValue("123");
    expect(screen.getByPlaceholderText("Apartamento 101")).toHaveValue("Casa");
    expect(screen.getByPlaceholderText("58135-000")).toHaveValue("58135-000");
    expect(screen.getByPlaceholderText("Esperança")).toHaveValue("Esperança");
    expect(screen.getByPlaceholderText("Centro")).toHaveValue("Centro");

    expect(latestState.address).toMatchObject({
      street: "Rua das Flores",
      number: "123",
      cep: "58135-000",
      city: "Esperança",
      neighborhood: "Centro",
      state: "PB",
    });
  });

  it("mantém o comprovante de residência já anexado ao copiar o endereço", async () => {
    const file = new File(["comprovante"], "comprovante.pdf", {
      type: "application/pdf",
    });

    render(<Harness initial={buildState({ proofOfAddress: file })} />);

    await waitFor(() =>
      expect(screen.getByPlaceholderText("Adielson Assis Alves")).toHaveValue(
        "Rua das Flores",
      ),
    );
    expect(latestState.address.proofOfAddress).toBe(file);
    expect(screen.getByText("Arquivo: comprovante.pdf")).toBeInTheDocument();
  });

  it("não copia quando o endereço do paciente já possui dados", async () => {
    render(
      <Harness initial={buildState({ street: "Rua do Paciente", cep: "58000-000" })} />,
    );

    await waitFor(() =>
      expect(screen.getByPlaceholderText("Adielson Assis Alves")).toHaveValue(
        "Rua do Paciente",
      ),
    );
    expect(latestState.address.street).toBe("Rua do Paciente");
    expect(latestState.address.city).toBe("");
  });

  it("não copia quando 'reside junto' não está marcado", async () => {
    render(<Harness initial={buildState({}, false)} />);

    await waitFor(() =>
      expect(screen.getByPlaceholderText("Adielson Assis Alves")).toHaveValue(""),
    );
    expect(latestState.address.street).toBe("");
  });
});
