import { beforeEach, describe, expect, it, vi } from "vitest";
import { act, renderHook, waitFor } from "@testing-library/react";
import { bffFetchJson } from "@/lib/bff-client";
import { useFetchServiceTypes } from "./use-fetch-service-types";

vi.mock("@/lib/bff-client", () => ({ bffFetchJson: vi.fn() }));

describe("useFetchServiceTypes", () => {
  beforeEach(() => vi.clearAllMocks());

  it("fetches the list and supports refetch", async () => {
    const first = [{ id: 1, area: "Fonoaudiologia" }];
    const second = [{ id: 2, area: "Psicologia" }];
    vi.mocked(bffFetchJson).mockResolvedValueOnce(first).mockResolvedValueOnce(second);
    const { result } = renderHook(() => useFetchServiceTypes());

    await waitFor(() => expect(result.current.loading).toBe(false));
    expect(result.current.serviceTypes).toEqual(first);

    await act(async () => result.current.refetch());
    expect(bffFetchJson).toHaveBeenCalledTimes(2);
    expect(result.current.serviceTypes).toEqual(second);
    expect(result.current.error).toBeNull();
  });

  it("exposes an error when the API request fails", async () => {
    vi.mocked(bffFetchJson).mockRejectedValueOnce(new Error("Falha ao buscar tipos"));
    const { result } = renderHook(() => useFetchServiceTypes());

    await waitFor(() => expect(result.current.loading).toBe(false));
    expect(result.current.error).toBe("Falha ao buscar tipos");
  });
});
