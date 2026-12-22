import { beforeEach, describe, expect, it, vi } from "vitest";
import { act, renderHook, waitFor } from "@testing-library/react";
import { toast } from "react-toastify";
import { bffFetchJson } from "@/lib/bff-client";
import { useServiceTypeEdit } from "./use-service-type-edit";

const push = vi.fn();
const refresh = vi.fn();
const router = { push, refresh };
vi.mock("next/navigation", () => ({ useRouter: () => router }));
vi.mock("@/lib/bff-client", () => ({ bffFetchJson: vi.fn() }));
vi.mock("react-toastify", () => ({ toast: { error: vi.fn(), success: vi.fn() } }));

describe("useServiceTypeEdit", () => {
  beforeEach(() => vi.clearAllMocks());

  it("loads the service type into the form and submits its update", async () => {
    vi.mocked(bffFetchJson)
      .mockResolvedValueOnce({ area: "Fonoaudiologia" })
      .mockResolvedValueOnce(undefined);
    const { result } = renderHook(() => useServiceTypeEdit("7"));

    await waitFor(() => expect(result.current.form.getValues("area")).toBe("Fonoaudiologia"));
    await act(async () => result.current.onSubmit({ area: "Psicologia" }));

    expect(bffFetchJson).toHaveBeenNthCalledWith(1, "/apae-geral/api/service-types/7");
    expect(bffFetchJson).toHaveBeenNthCalledWith(2, "/apae-geral/api/service-types/7", {
      method: "PUT",
      body: JSON.stringify({ area: "Psicologia" }),
    });
    expect(toast.success).toHaveBeenCalledWith("Tipo de atendimento atualizado com sucesso!");
    expect(push).toHaveBeenCalledWith("/service-types");
    expect(refresh).toHaveBeenCalledOnce();
  });

  it("shows a toast and redirects when loading fails", async () => {
    vi.mocked(bffFetchJson).mockRejectedValueOnce(new Error("Falha ao carregar tipo"));
    renderHook(() => useServiceTypeEdit("7"));

    await waitFor(() => expect(push).toHaveBeenCalledWith("/service-types"));
    expect(toast.error).toHaveBeenCalledWith("Falha ao carregar tipo");
  });

  it("shows a toast when submitting the update fails", async () => {
    vi.mocked(bffFetchJson).mockResolvedValueOnce({ area: "Fonoaudiologia" });
    const { result } = renderHook(() => useServiceTypeEdit("7"));
    await waitFor(() => expect(result.current.form.getValues("area")).toBe("Fonoaudiologia"));
    vi.mocked(bffFetchJson).mockRejectedValueOnce(new Error("Falha ao atualizar tipo"));

    await act(async () => result.current.onSubmit({ area: "Psicologia" }));

    expect(toast.error).toHaveBeenCalledWith("Falha ao atualizar tipo");
    expect(push).not.toHaveBeenCalled();
  });
});
