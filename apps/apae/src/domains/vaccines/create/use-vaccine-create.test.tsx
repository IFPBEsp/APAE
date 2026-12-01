import { describe, it, expect, vi, beforeEach } from "vitest";
import {
  render,
  screen,
  fireEvent,
  waitFor,
  renderHook,
  act,
} from "@testing-library/react";
import NewVaccinePage from "@/app/vaccines/new/page";
import { useVaccineCreate } from "./use-vaccine-create";

const push = vi.fn();
const back = vi.fn();
const createVaccineMock = vi.fn();

vi.mock("next/navigation", () => ({
  useRouter: () => ({ push, back }),
}));

vi.mock("@/domains/vaccines/use-vaccines", () => ({
  useVaccinesContext: () => ({
    createVaccine: createVaccineMock,
  }),
}));

function createDeferred<T = void>() {
  let resolve!: (value: T | PromiseLike<T>) => void;
  let reject!: (reason?: unknown) => void;
  const promise = new Promise<T>((res, rej) => {
    resolve = res;
    reject = rej;
  });
  return { promise, resolve, reject };
}

describe("useVaccineCreate e criação de vacina", () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it("envia os dados da nova vacina e navega para /vaccines apenas após o sucesso", async () => {
    const deferred = createDeferred<void>();
    createVaccineMock.mockReturnValueOnce(deferred.promise);

    const { result } = renderHook(() => useVaccineCreate());

    let submitPromise!: Promise<void>;
    act(() => {
      submitPromise = result.current.createVaccine({ name: "Hepatite B" });
    });

    expect(result.current.isSubmitting).toBe(true);
    expect(createVaccineMock).toHaveBeenCalledWith({ name: "Hepatite B" });
    expect(push).not.toHaveBeenCalled();

    await act(async () => {
      deferred.resolve();
      await submitPromise;
    });

    expect(push).toHaveBeenCalledWith("/vaccines");
    expect(result.current.isSubmitting).toBe(false);
  });

  it("não navega e encerra o estado de envio (isSubmitting = false) quando a criação falha", async () => {
    const deferred = createDeferred<void>();
    createVaccineMock.mockReturnValueOnce(deferred.promise);

    const { result } = renderHook(() => useVaccineCreate());

    let submitPromise!: Promise<void>;
    act(() => {
      submitPromise = result.current.createVaccine({ name: "Hepatite B" });
    });

    expect(result.current.isSubmitting).toBe(true);

    await act(async () => {
      deferred.reject(new Error("Erro ao criar vacina"));
      await submitPromise;
    });

    expect(push).not.toHaveBeenCalled();
    expect(result.current.isSubmitting).toBe(false);
  });

  it("integra com o formulário na página de criação, desabilitando o botão durante o envio e navegando ao concluir", async () => {
    const deferred = createDeferred<void>();
    createVaccineMock.mockReturnValueOnce(deferred.promise);

    render(<NewVaccinePage />);

    fireEvent.input(screen.getByLabelText("Nome da Vacina"), {
      target: { value: "BCG" },
    });
    fireEvent.click(screen.getByRole("button", { name: "Salvar" }));

    await waitFor(() => {
      expect(createVaccineMock).toHaveBeenCalledWith({ name: "BCG" });
    });

    expect(screen.getByRole("button", { name: "Salvando..." })).toBeDisabled();
    expect(push).not.toHaveBeenCalled();

    await act(async () => {
      deferred.resolve();
      await deferred.promise;
    });

    await waitFor(() => {
      expect(push).toHaveBeenCalledWith("/vaccines");
    });
  });
});
