import { describe, it, expect, vi, beforeEach } from "vitest";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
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
import { MembersRegisterStep } from "@/domains/patients/hooks/register-context/types";
import { MAX_FILE_SIZE_BYTES } from "@/lib/constants";

const { contextRef, pathnameMock } = vi.hoisted(() => ({
  contextRef: { current: null as MembersRegisterContextData | null },
  pathnameMock: vi.fn(),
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
  usePathname: pathnameMock,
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
const PROOF_LABEL = "Comprovante de Residência (opcional)";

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
      setGuardianData: (data) =>
        dispatch({ type: "SET_GUARDIAN_DATA", payload: data }),
      setProfileData: vi.fn(),
      setStep: (step) => dispatch({ type: "SET_STEP", payload: step }),
      loadAllData: vi.fn(),
    },
    register: vi.fn(),
  };

  return (
    <>
      <button onClick={() => contextRef.current?.setters.setGuardianData({
        residesWithPatient: true,
      })}>
        Marcar que o responsável reside com o paciente
      </button>
      <MembersRegisterAddressPage />
    </>
  );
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
    pathnameMock.mockReturnValue("/patients/create/address");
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

  it("mantém o comprovante já anexado ao copiar e limpa a seleção ao remover", async () => {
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
    expect(screen.getByText("Selecionado: comprovante.pdf")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Remover" }));
    expect(latestState.address.proofOfAddress).toBeUndefined();
    expect(screen.queryByText("Selecionado: comprovante.pdf")).not.toBeInTheDocument();
  });

  it("preserva o comprovante escolhido no formulário ao copiar e limpa o contexto ao remover", async () => {
    const file = new File(["comprovante"], "comprovante.pdf", {
      type: "application/pdf",
    });
    render(<Harness initial={buildState({}, false)} />);
    fireEvent.change(screen.getByLabelText(PROOF_LABEL), { target: { files: [file] } });
    fireEvent.click(screen.getByRole("button", { name: /marcar que o responsável/i }));

    await waitFor(() => expect(latestState.address.proofOfAddress).toBe(file));
    expect(screen.getByPlaceholderText("Adielson Assis Alves")).toHaveValue("Rua das Flores");
    expect(screen.getByText("Selecionado: comprovante.pdf")).toBeInTheDocument();

    const street = screen.getByPlaceholderText("Adielson Assis Alves");
    fireEvent.change(street, { target: { value: "Rua do Paciente" } });
    fireEvent.click(screen.getByRole("button", { name: "Remover" }));
    expect(latestState.address.proofOfAddress).toBeUndefined();
    expect(screen.queryByText("Selecionado: comprovante.pdf")).not.toBeInTheDocument();
    expect(street).toHaveValue("Rua do Paciente");
  });

  it("bloqueia o avanço com comprovante acima de 10MB e avança após limpar", async () => {
    const largeFile = new File(
      [new Uint8Array(MAX_FILE_SIZE_BYTES + 1)],
      "grande.pdf",
      { type: "application/pdf" },
    );
    render(<Harness initial={{ ...buildState(), step: MembersRegisterStep.ADDRESS }} />);
    const input = screen.getByLabelText(PROOF_LABEL);
    const message = "O arquivo excede o limite máximo permitido de 10MB";

    fireEvent.change(input, { target: { files: [largeFile] } });
    expect(screen.getByText(message)).toBeInTheDocument();
    expect(fireEvent.submit(input.closest("form")!)).toBe(false);
    expect(latestState.step).toBe(MembersRegisterStep.ADDRESS);

    fireEvent.click(screen.getByRole("button", { name: "Limpar seleção" }));
    expect(screen.queryByText(message)).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Próximo" }));

    await waitFor(() => expect(latestState.step).toBe(MembersRegisterStep.ADDITIONALS));
    expect(latestState.address.proofOfAddress).toBeUndefined();
  });

  it("exibe o comprovante de residência durante a edição", () => {
    pathnameMock.mockReturnValue("/patients/123/edit/address");
    render(<Harness initial={buildState()} />);
    expect(screen.getByLabelText(PROOF_LABEL)).toBeInTheDocument();
  });

  it("exibe indicação de arquivo atual e link Visualizar para comprovante existente na edição", () => {
    pathnameMock.mockReturnValue("/patients/123/edit/address");
    const initial: MembersRegisterState = {
      ...buildState(),
      existingPersonalDocuments: {
        PROOF_OF_ADDRESS: {
          id: "doc-proof",
          name: "comprovante.pdf",
          category: "PERSONAL",
          type: "PROOF_OF_ADDRESS",
          owner: "123",
          year: 2025,
          url: "https://example.com/comprovante.pdf",
        },
      },
    };

    render(<Harness initial={initial} />);

    expect(screen.getByText("Arquivo atual anexado")).toBeInTheDocument();
    const link = screen.getByRole("link", { name: "Visualizar" });
    expect(link).toHaveAttribute("href", "https://example.com/comprovante.pdf");
  });

  it("bloqueia o avanço ao selecionar comprovante inválido na edição", () => {
    pathnameMock.mockReturnValue("/patients/123/edit/address");
    const largeFile = new File(
      [new Uint8Array(MAX_FILE_SIZE_BYTES + 1)],
      "grande.pdf",
      { type: "application/pdf" },
    );

    render(
      <Harness
        initial={{ ...buildState(), step: MembersRegisterStep.ADDRESS }}
      />,
    );

    const input = screen.getByLabelText(PROOF_LABEL);
    const message = "O arquivo excede o limite máximo permitido de 10MB";

    fireEvent.change(input, { target: { files: [largeFile] } });
    expect(screen.getByText(message)).toBeInTheDocument();
    expect(fireEvent.submit(input.closest("form")!)).toBe(false);
    expect(latestState.step).toBe(MembersRegisterStep.ADDRESS);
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
