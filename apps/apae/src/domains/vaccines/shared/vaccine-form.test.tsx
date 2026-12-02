import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import { VaccineForm } from "./vaccine-form";

const push = vi.fn();
const back = vi.fn();

vi.mock("next/navigation", () => ({
  useRouter: () => ({ push, back }),
}));

describe("VaccineForm", () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it("exibe os valores iniciais na edição", () => {
    render(
      <VaccineForm
        title="Editar Vacina"
        submitLabel="Atualizar"
        submittingLabel="Atualizando..."
        isSubmitting={false}
        defaultValues={{ name: "Hepatite B" }}
        onSubmit={vi.fn().mockResolvedValue(undefined)}
      />,
    );

    expect(screen.getByDisplayValue("Hepatite B")).toBeInTheDocument();
  });

  it("envia o formulário com nome válido", async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);

    render(
      <VaccineForm
        title="Nova Vacina"
        submitLabel="Salvar"
        submittingLabel="Salvando..."
        isSubmitting={false}
        onSubmit={onSubmit}
      />,
    );

    fireEvent.input(screen.getByLabelText("Nome da Vacina"), {
      target: { value: "Hepatite B" },
    });
    fireEvent.click(screen.getByRole("button", { name: "Salvar" }));

    await waitFor(() => {
      expect(onSubmit).toHaveBeenCalledWith(
        { name: "Hepatite B" },
        expect.anything(),
      );
    });
  });

  it("bloqueia o envio com nome vazio e exibe a mensagem de validação", async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);

    render(
      <VaccineForm
        title="Nova Vacina"
        submitLabel="Salvar"
        submittingLabel="Salvando..."
        isSubmitting={false}
        onSubmit={onSubmit}
      />,
    );

    fireEvent.click(screen.getByRole("button", { name: "Salvar" }));

    expect(
      await screen.findByText("O nome é obrigatório."),
    ).toBeInTheDocument();
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it("mantém o botão de envio desabilitado e com o texto de carregamento durante o envio", () => {
    render(
      <VaccineForm
        title="Nova Vacina"
        submitLabel="Salvar"
        submittingLabel="Salvando..."
        isSubmitting={true}
        onSubmit={vi.fn().mockResolvedValue(undefined)}
      />,
    );

    const submitButton = screen.getByRole("button", { name: "Salvando..." });
    expect(submitButton).toBeDisabled();
  });
});
