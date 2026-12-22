import { beforeEach, describe, expect, it, vi } from "vitest";
import { act, renderHook } from "@testing-library/react";
import { bffFetchJson } from "@/lib/bff-client";
import { useCreateServiceType } from "./use-create-service-type";

vi.mock("@/lib/bff-client", () => ({ bffFetchJson: vi.fn() }));

describe("useCreateServiceType", () => {
  beforeEach(() => vi.clearAllMocks());

  it("creates a service type and returns it", async () => {
    const created = { id: 7, area: "Fonoaudiologia" };
    vi.mocked(bffFetchJson).mockResolvedValueOnce(created);
    const { result } = renderHook(() => useCreateServiceType());

    await act(async () => {
      await expect(result.current.create("Fonoaudiologia")).resolves.toEqual(created);
    });

    expect(bffFetchJson).toHaveBeenCalledWith("/apae-geral/api/service-types", {
      method: "POST",
      body: JSON.stringify({ area: "Fonoaudiologia" }),
    });
    expect(result.current.loading).toBe(false);
    expect(result.current.error).toBeNull();
  });

  it("sets the API error and rethrows it", async () => {
    const error = new Error("Falha ao criar tipo");
    vi.mocked(bffFetchJson).mockRejectedValueOnce(error);
    const { result } = renderHook(() => useCreateServiceType());

    await act(async () => {
      await expect(result.current.create("Fonoaudiologia")).rejects.toBe(error);
    });

    expect(result.current.error).toBe("Falha ao criar tipo");
    expect(result.current.loading).toBe(false);
  });
});
