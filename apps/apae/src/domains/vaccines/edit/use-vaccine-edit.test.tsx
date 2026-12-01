import { describe, it, expect, vi, beforeEach } from "vitest";
import {
  render,
  screen,
  fireEvent,
  waitFor,
  renderHook,
  act,
} from "@testing-library/react";
import { toast } from "react-toastify";
import EditVaccinePage from "@/app/vaccines/[id]/edit/page";
import { fetchVaccineApi } from "../vaccines.api";
import { useVaccineEdit } from "./use-vaccine-edit";

vi.mock("../vaccines.api");
vi.mock("react-toastify", () => ({
  toast: { success: vi.fn(), error: vi.fn() },
}));

const push = vi.fn();
const back = vi.fn();
const updateVaccineMock = vi.fn();

vi.mock("next/navigation", () => ({
  useRouter: () => ({ push, back }),
  useParams: () => ({ id: "vac-1" }),
}));

vi.mock("@/domains/vaccines/use-vaccines", () => ({
  useVaccinesContext: () => ({
    updateVaccine: updateVaccineMock,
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

const vaccineMock = {
  id: "vac-1",
  name: "Hepatite B",
  hasPatient: false,
};

describe("useVaccineEdit e edição de vacina", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(fetchVaccineApi).mockResolvedValue(vaccineMock);
  });

  it("carrega a vacina pelo id ao montar", async () => {
    const { result } = renderHook(() => useVaccineEdit("vac-1"));

    await waitFor(() => {
      expect(result.current.vaccine).toEqual(vaccineMock);
    });
    expect(fetchVaccineApi).toHaveBeenCalledWith("vac-1");
  });

  it("exibe erro e redireciona para /vaccines quando o carregamento por id falha", async () => {
    vi.mocked(fetchVaccineApi).mockRejectedValueOnce(new Error("Não encontrada"));

    renderHook(() => useVaccineEdit("vac-1"));

    await waitFor(() => {
      expect(toast.error).toHaveBeenCalledWith("Erro ao carregar a vacina.");
    });
    expect(push).toHaveBeenCalledWith("/vaccines");
  });

  it("envia os dados atualizados e navega para /vaccines apenas após o sucesso", async () => {
    const deferred = createDeferred<void>();
    updateVaccineMock.mockReturnValueOnce(deferred.promise);

    const { result } = renderHook(() => useVaccineEdit("vac-1"));

    await waitFor(() => {
      expect(result.current.vaccine).toEqual(vaccineMock);
    });

    let submitPromise!: Promise<void>;
    act(() => {
      submitPromise = result.current.updateVaccine({
        id: "vac-1",
        name: "Tríplice Viral",
      });
    });

    expect(result.current.isSubmitting).toBe(true);
    expect(updateVaccineMock).toHaveBeenCalledWith({
      id: "vac-1",
      name: "Tríplice Viral",
    });
    expect(push).not.toHaveBeenCalled();

    await act(async () => {
      deferred.resolve();
      await submitPromise;
    });

    expect(push).toHaveBeenCalledWith("/vaccines");
    expect(result.current.isSubmitting).toBe(false);
  });

  it("não navega e encerra o estado de envio (isSubmitting = false) quando a edição falha", async () => {
    const deferred = createDeferred<void>();
    updateVaccineMock.mockReturnValueOnce(deferred.promise);

    const { result } = renderHook(() => useVaccineEdit("vac-1"));

    await waitFor(() => {
      expect(result.current.vaccine).toEqual(vaccineMock);
    });

    let submitPromise!: Promise<void>;
    act(() => {
      submitPromise = result.current.updateVaccine({
        id: "vac-1",
        name: "Tríplice Viral",
      });
    });

    expect(result.current.isSubmitting).toBe(true);

    await act(async () => {
      deferred.reject(new Error("Falha ao atualizar"));
      await submitPromise;
    });

    expect(push).not.toHaveBeenCalled();
    expect(result.current.isSubmitting).toBe(false);
  });

  it("carrega o valor inicial no formulário de edição, envia o novo nome e bloqueia nome vazio", async () => {
    updateVaccineMock.mockResolvedValueOnce(undefined);

    render(<EditVaccinePage />);

    expect(await screen.findByDisplayValue("Hepatite B")).toBeInTheDocument();

    fireEvent.input(screen.getByLabelText("Nome da Vacina"), {
      target: { value: "" },
    });
    fireEvent.click(screen.getByRole("button", { name: "Atualizar" }));

    expect(
      await screen.findByText("O nome é obrigatório."),
    ).toBeInTheDocument();
    expect(updateVaccineMock).not.toHaveBeenCalled();

    fireEvent.input(screen.getByLabelText("Nome da Vacina"), {
      target: { value: "Tríplice Viral" },
    });
    fireEvent.click(screen.getByRole("button", { name: "Atualizar" }));

    await waitFor(() => {
      expect(updateVaccineMock).toHaveBeenCalledWith({
        id: "vac-1",
        name: "Tríplice Viral",
      });
    });
    expect(push).toHaveBeenCalledWith("/vaccines");
  });
});
