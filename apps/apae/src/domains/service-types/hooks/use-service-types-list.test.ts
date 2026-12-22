import { beforeEach, describe, expect, it, vi } from "vitest";
import { renderHook, waitFor } from "@testing-library/react";
import { toast } from "react-toastify";
import { bffFetchJson } from "@/lib/bff-client";
import { useServiceTypesList } from "./use-service-types-list";

vi.mock("@/lib/bff-client", () => ({ bffFetchJson: vi.fn() }));
vi.mock("react-toastify", () => ({ toast: { error: vi.fn() } }));

describe("useServiceTypesList", () => {
  beforeEach(() => vi.clearAllMocks());

  it("loads service types and filters by area", async () => {
    vi.mocked(bffFetchJson).mockResolvedValueOnce([
      { id: 1, area: "Fonoaudiologia" },
      { id: 2, area: "Psicologia" },
    ]);
    const { result } = renderHook(() => useServiceTypesList("fono"));

    await waitFor(() => expect(result.current.loading).toBe(false));

    expect(bffFetchJson).toHaveBeenCalledWith("/apae-geral/api/service-types");
    expect(result.current.serviceTypes).toEqual([{ id: 1, area: "Fonoaudiologia" }]);
    expect(result.current.error).toBeNull();
  });

  it("sets error and shows a toast when loading fails", async () => {
    vi.mocked(bffFetchJson).mockRejectedValueOnce(new Error("Falha ao listar tipos"));
    const { result } = renderHook(() => useServiceTypesList(""));

    await waitFor(() => expect(result.current.loading).toBe(false));

    expect(result.current.error).toBe("Falha ao listar tipos");
    expect(toast.error).toHaveBeenCalledWith("Falha ao listar tipos");
  });
});
