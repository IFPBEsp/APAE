import { useState } from "react";
import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import { MAX_FILE_SIZE_BYTES } from "@/lib/constants";
import { DocumentUpload } from "./DocumentUpload";

const makeFile = (name: string, type: string, size = 1024) =>
  new File([new Uint8Array(size)], name, { type });

function ControlledMultipleDocumentUpload({
  onFilesChangeSpy,
}: {
  onFilesChangeSpy?: (files: File[]) => void;
}) {
  const [files, setFiles] = useState<File[]>([]);

  return (
    <DocumentUpload
      id="anexo-qualquer"
      label="Anexo qualquer"
      multiple
      files={files}
      onFilesChange={(nextFiles) => {
        setFiles(nextFiles);
        onFilesChangeSpy?.(nextFiles);
      }}
    />
  );
}

describe("DocumentUpload - modo multiple (#1085)", () => {
  it("mantém o PDF em 'Selecionado(s)' e lista o .txt como recusado com motivo de formato inválido ao selecionar ambos juntos", () => {
    const onFilesChange = vi.fn();
    render(
      <ControlledMultipleDocumentUpload onFilesChangeSpy={onFilesChange} />,
    );

    const pdfFile = makeFile("curriculo.pdf", "application/pdf");
    const txtFile = makeFile("notas.txt", "text/plain");
    const input = screen.getByLabelText("Anexo qualquer");

    fireEvent.change(input, {
      target: { files: [pdfFile, txtFile] },
    });

    expect(onFilesChange).toHaveBeenCalledWith([pdfFile]);
    expect(screen.getByText("Selecionado(s): curriculo.pdf")).toBeInTheDocument();
    expect(
      screen.getByText(
        "notas.txt: Formato inválido. Use PDF, DOCX, PNG, JPG ou WEBP",
      ),
    ).toBeInTheDocument();
  });

  it("rejeita arquivo acima de 10MB mostrando o nome do arquivo e a mensagem de limite de tamanho", () => {
    const onFilesChange = vi.fn();
    render(
      <ControlledMultipleDocumentUpload onFilesChangeSpy={onFilesChange} />,
    );

    const oversizedPdf = makeFile(
      "arquivo-grande.pdf",
      "application/pdf",
      MAX_FILE_SIZE_BYTES + 1,
    );
    const input = screen.getByLabelText("Anexo qualquer");

    fireEvent.change(input, {
      target: { files: [oversizedPdf] },
    });

    expect(onFilesChange).toHaveBeenCalledWith([]);
    expect(screen.queryByText(/Selecionado\(s\):/)).not.toBeInTheDocument();
    expect(
      screen.getByText(
        "arquivo-grande.pdf: O arquivo excede o limite máximo permitido de 10MB",
      ),
    ).toBeInTheDocument();
  });

  it("lista múltiplos arquivos recusados com o motivo específico de cada um (formato e tamanho) e mantém os válidos (PDF e DOCX)", () => {
    const onFilesChange = vi.fn();
    render(
      <ControlledMultipleDocumentUpload onFilesChangeSpy={onFilesChange} />,
    );

    const validPdf = makeFile("laudo.pdf", "application/pdf");
    const validDocx = makeFile(
      "relatorio.docx",
      "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    );
    const invalidTxt = makeFile("rascunho.txt", "text/plain");
    const oversizedImg = makeFile(
      "foto-pesada.png",
      "image/png",
      MAX_FILE_SIZE_BYTES + 1,
    );

    const input = screen.getByLabelText("Anexo qualquer");
    fireEvent.change(input, {
      target: { files: [validPdf, invalidTxt, validDocx, oversizedImg] },
    });

    expect(onFilesChange).toHaveBeenCalledWith([validPdf, validDocx]);
    expect(
      screen.getByText("Selecionado(s): laudo.pdf, relatorio.docx"),
    ).toBeInTheDocument();
    expect(
      screen.getByText(
        "rascunho.txt: Formato inválido. Use PDF, DOCX, PNG, JPG ou WEBP",
      ),
    ).toBeInTheDocument();
    expect(
      screen.getByText(
        "foto-pesada.png: O arquivo excede o limite máximo permitido de 10MB",
      ),
    ).toBeInTheDocument();
  });

  it("limpa os arquivos selecionados e a lista de recusados ao clicar em Remover", () => {
    const onFilesChange = vi.fn();
    render(
      <ControlledMultipleDocumentUpload onFilesChangeSpy={onFilesChange} />,
    );

    const pdfFile = makeFile("curriculo.pdf", "application/pdf");
    const txtFile = makeFile("notas.txt", "text/plain");
    const input = screen.getByLabelText("Anexo qualquer");

    fireEvent.change(input, {
      target: { files: [pdfFile, txtFile] },
    });

    expect(screen.getByText("Selecionado(s): curriculo.pdf")).toBeInTheDocument();
    expect(
      screen.getByText(
        "notas.txt: Formato inválido. Use PDF, DOCX, PNG, JPG ou WEBP",
      ),
    ).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Remover" }));

    expect(onFilesChange).toHaveBeenLastCalledWith([]);
    expect(screen.queryByText(/Selecionado\(s\):/)).not.toBeInTheDocument();
    expect(
      screen.queryByText(
        "notas.txt: Formato inválido. Use PDF, DOCX, PNG, JPG ou WEBP",
      ),
    ).not.toBeInTheDocument();
  });
});
