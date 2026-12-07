import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import { useEffect } from "react";
import MembersRegisterPersonalPage from "./page";
import {
  MembersRegisterProvider,
  MembersRegisterStep,
  useMembersRegisterContext,
} from "@/domains/patients/hooks/use-members-register-context";
import { initialState } from "@/domains/patients/hooks/register-context/reducer";
import type { MembersRegisterState } from "@/domains/patients/hooks/register-context/types";

const { pathnameMock } = vi.hoisted(() => ({ pathnameMock: vi.fn() }));

vi.mock("next/navigation", () => ({
  useRouter: () => ({ push: vi.fn(), back: vi.fn() }),
  usePathname: pathnameMock,
  useParams: () => ({}),
}));

const MATRICULA_32_DIGITOS = "12345678901234567890123456789012";
const CERTIDAO_MENOS_32_DIGITOS = "12345";
const DICA_TEXTO = "Certidão sem matrícula: informe cartório, livro e folha";
const DOCUMENT_LABELS = [
  "Cópia do CPF (opcional)",
  "Cópia do RG (opcional)",
  "Cópia da Certidão de Nascimento (opcional)",
];

function StateProbe({ initial }: { initial: MembersRegisterState }) {
  const {
    state: { personal, step },
    setters: { loadAllData },
  } = useMembersRegisterContext();

  useEffect(() => loadAllData(initial), [initial, loadAllData]);

  return (
    <>
      <output aria-label="Etapa atual">{step}</output>
      <output aria-label="Campo CPF no contexto">{personal.cpfFile?.name}</output>
    </>
  );
}

function validState(): MembersRegisterState {
  return {
    ...initialState,
    personal: {
      ...initialState.personal,
      name: "João da Silva",
      cpf: "529.982.247-25",
      cns: "123 4567 8901 2345",
      birth: {
        ...initialState.personal.birth,
        certificate: MATRICULA_32_DIGITOS,
        date: new Date(2010, 0, 1),
        place: "Esperança",
      },
    },
  };
}

function renderPage(initial?: MembersRegisterState) {
  return render(
    <MembersRegisterProvider>
      {initial && <StateProbe initial={initial} />}
      <MembersRegisterPersonalPage />
    </MembersRegisterProvider>,
  );
}

describe("MembersRegisterPersonalPage - Cartório, Livro e Folha (#1132)", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    pathnameMock.mockReturnValue("/patients/create/personal");
  });

  it.each(DOCUMENT_LABELS)("valida imediatamente e permite remover o arquivo em %s", (label) => {
    renderPage();
    const input = screen.getByLabelText(label);
    const invalid = new File(["cópia"], "copia.txt", { type: "text/plain" });
    const valid = new File(["cópia"], "copia.docx", {
      type: "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    });
    const message = "Formato inválido. Use PDF, DOCX, PNG, JPG ou WEBP";

    fireEvent.change(input, { target: { files: [invalid] } });
    expect(screen.getByText(message)).toBeInTheDocument();

    fireEvent.change(input, { target: { files: [valid] } });
    expect(screen.queryByText(message)).not.toBeInTheDocument();
    expect(screen.getByText("Selecionado: copia.docx")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Remover" }));
    expect(screen.queryByText("Selecionado: copia.docx")).not.toBeInTheDocument();
  });

  it("bloqueia o avanço após rejeitar um arquivo e avança após limpar a seleção", async () => {
    renderPage(validState());
    const input = screen.getByLabelText(DOCUMENT_LABELS[2]);
    const invalid = new File(["cópia"], "copia.txt", { type: "text/plain" });
    const message = "Formato inválido. Use PDF, DOCX, PNG, JPG ou WEBP";

    fireEvent.change(input, { target: { files: [invalid] } });
    expect(fireEvent.submit(input.closest("form")!)).toBe(false);
    expect(screen.getByLabelText("Etapa atual")).toHaveTextContent(MembersRegisterStep.PERSONAL);
    expect(screen.getByText(message)).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Limpar seleção" }));
    expect(screen.queryByText(message)).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Próximo" }));

    await waitFor(() =>
      expect(screen.getByLabelText("Etapa atual")).toHaveTextContent(MembersRegisterStep.KINSHIPS),
    );
  });

  it("remove o arquivo do contexto e mantém os dados pessoais em edição no formulário", () => {
    const initial = validState();
    initial.personal.cpfFile = new File(["cópia"], "cpf.pdf", {
      type: "application/pdf",
    });

    renderPage(initial);
    const nameInput = screen.getByLabelText("Nome Completo *");
    fireEvent.change(nameInput, { target: { value: "Maria da Silva" } });
    expect(screen.getByLabelText("Campo CPF no contexto")).toHaveTextContent("cpf.pdf");

    fireEvent.click(screen.getByRole("button", { name: "Remover" }));
    expect(screen.getByLabelText("Campo CPF no contexto")).toBeEmptyDOMElement();
    expect(screen.queryByText("Selecionado: cpf.pdf")).not.toBeInTheDocument();
    expect(nameInput).toHaveValue("Maria da Silva");
  });

  it("exibe os três campos de documentos pessoais durante a edição do paciente", () => {
    pathnameMock.mockReturnValue("/patients/123/edit/personal");

    renderPage(validState());

    for (const label of DOCUMENT_LABELS) {
      expect(screen.getByLabelText(label)).toBeInTheDocument();
    }
  });

  it("exibe indicação de arquivo atual e links Visualizar quando há documentos existentes na edição", async () => {
    pathnameMock.mockReturnValue("/patients/123/edit/personal");
    const initial: MembersRegisterState = {
      ...validState(),
      existingPersonalDocuments: {
        CPF: {
          id: "doc-cpf",
          name: "cpf.pdf",
          category: "PERSONAL",
          type: "CPF",
          owner: "123",
          year: 2025,
          url: "https://example.com/cpf.pdf",
        },
        RG: {
          id: "doc-rg",
          name: "rg.pdf",
          category: "PERSONAL",
          type: "RG",
          owner: "123",
          year: 2025,
          url: "https://example.com/rg.pdf",
        },
        BIRTH_CERTIFICATE: {
          id: "doc-birth",
          name: "certidao.pdf",
          category: "PERSONAL",
          type: "BIRTH_CERTIFICATE",
          owner: "123",
          year: 2025,
          url: "https://example.com/certidao.pdf",
        },
      },
    };

    renderPage(initial);

    await waitFor(() => {
      expect(screen.getAllByText("Arquivo atual anexado")).toHaveLength(3);
    });

    const links = screen.getAllByRole("link", { name: "Visualizar" });
    expect(links).toHaveLength(3);
    expect(links.map((link) => link.getAttribute("href"))).toEqual([
      "https://example.com/cpf.pdf",
      "https://example.com/rg.pdf",
      "https://example.com/certidao.pdf",
    ]);
  });

  it("exibe erro e bloqueia o avanço ao selecionar arquivo inválido na edição", () => {
    pathnameMock.mockReturnValue("/patients/123/edit/personal");

    renderPage(validState());
    const input = screen.getByLabelText(DOCUMENT_LABELS[0]);
    const invalid = new File(["cópia"], "cpf.txt", { type: "text/plain" });
    const message = "Formato inválido. Use PDF, DOCX, PNG, JPG ou WEBP";

    fireEvent.change(input, { target: { files: [invalid] } });
    expect(screen.getByText(message)).toBeInTheDocument();
    expect(fireEvent.submit(input.closest("form")!)).toBe(false);
    expect(screen.getByLabelText("Etapa atual")).toHaveTextContent(
      MembersRegisterStep.PERSONAL,
    );
  });

  it("não exibe os campos de cartório, livro e folha quando o campo da certidão está vazio", () => {
    renderPage();

    expect(screen.queryByLabelText(/cartório/i)).not.toBeInTheDocument();
    expect(screen.queryByLabelText(/livro/i)).not.toBeInTheDocument();
    expect(screen.queryByLabelText(/folha/i)).not.toBeInTheDocument();
    expect(screen.queryByText(DICA_TEXTO)).not.toBeInTheDocument();
  });

  it("exibe os campos e a dica quando a certidão possui entre 1 e 31 dígitos (< 32)", () => {
    renderPage();

    const certidaoInput = screen.getByLabelText(/^certidão de nascimento/i);
    fireEvent.change(certidaoInput, { target: { value: CERTIDAO_MENOS_32_DIGITOS } });

    expect(screen.getByLabelText(/cartório/i)).toBeInTheDocument();
    expect(screen.getByLabelText(/livro/i)).toBeInTheDocument();
    expect(screen.getByLabelText(/folha/i)).toBeInTheDocument();
    expect(screen.getByText(DICA_TEXTO)).toBeInTheDocument();
  });

  it("esconde os campos e a dica quando a certidão atinge 32 dígitos", () => {
    renderPage();

    const certidaoInput = screen.getByLabelText(/^certidão de nascimento/i);

    // Primeiro digita certidão curta (< 32)
    fireEvent.change(certidaoInput, { target: { value: CERTIDAO_MENOS_32_DIGITOS } });
    expect(screen.getByLabelText(/cartório/i)).toBeInTheDocument();
    expect(screen.getByText(DICA_TEXTO)).toBeInTheDocument();

    // Em seguida digita certidão com 32 dígitos
    fireEvent.change(certidaoInput, { target: { value: MATRICULA_32_DIGITOS } });

    expect(screen.queryByLabelText(/cartório/i)).not.toBeInTheDocument();
    expect(screen.queryByLabelText(/livro/i)).not.toBeInTheDocument();
    expect(screen.queryByLabelText(/folha/i)).not.toBeInTheDocument();
    expect(screen.queryByText(DICA_TEXTO)).not.toBeInTheDocument();
  });

  it("não limpa os valores do formulário quando os campos são escondidos e reexibidos", () => {
    renderPage();

    const certidaoInput = screen.getByLabelText(/^certidão de nascimento/i);

    // Exibe os campos
    fireEvent.change(certidaoInput, { target: { value: CERTIDAO_MENOS_32_DIGITOS } });

    const cartorioInput = screen.getByLabelText(/cartório/i) as HTMLInputElement;
    const livroInput = screen.getByLabelText(/livro/i) as HTMLInputElement;
    const folhaInput = screen.getByLabelText(/folha/i) as HTMLInputElement;

    fireEvent.change(cartorioInput, { target: { value: "1º Ofício de Registro" } });
    fireEvent.change(livroInput, { target: { value: "Livro A-12" } });
    fireEvent.change(folhaInput, { target: { value: "045" } });

    // Esconde ao mudar para 32 dígitos
    fireEvent.change(certidaoInput, { target: { value: MATRICULA_32_DIGITOS } });
    expect(screen.queryByLabelText(/cartório/i)).not.toBeInTheDocument();

    // Volta para menos de 32 dígitos
    fireEvent.change(certidaoInput, { target: { value: "9876" } });

    // Os campos reaparecem com os valores anteriores preservados
    expect((screen.getByLabelText(/cartório/i) as HTMLInputElement).value).toBe(
      "1º Ofício de Registro",
    );
    expect((screen.getByLabelText(/livro/i) as HTMLInputElement).value).toBe(
      "Livro A-12",
    );
    expect((screen.getByLabelText(/folha/i) as HTMLInputElement).value).toBe(
      "045",
    );
  });

  it("permite texto livre no livro (letras) e na folha (zeros à esquerda)", () => {
    renderPage();

    const certidaoInput = screen.getByLabelText(/^certidão de nascimento/i);
    fireEvent.change(certidaoInput, { target: { value: "123" } });

    const livroInput = screen.getByLabelText(/livro/i) as HTMLInputElement;
    const folhaInput = screen.getByLabelText(/folha/i) as HTMLInputElement;

    fireEvent.change(livroInput, { target: { value: "Livro B/2020-X" } });
    fireEvent.change(folhaInput, { target: { value: "0012" } });

    expect(livroInput.value).toBe("Livro B/2020-X");
    expect(folhaInput.value).toBe("0012");
  });
});
