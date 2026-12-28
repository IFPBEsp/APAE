import { beforeEach, describe, expect, it, vi } from "vitest";

const { bffFetchJsonMock } = vi.hoisted(() => ({ bffFetchJsonMock: vi.fn() }));

vi.mock("@/lib/bff-client", () => ({
  bffFetchJson: bffFetchJsonMock,
}));

import { fetchAppointmentCounts } from "./dashboard.api";

describe("fetchAppointmentCounts", () => {
  beforeEach(() => {
    bffFetchJsonMock.mockReset();
  });

  it("chama /apae-geral/api/appointments/counts e retorna os totais", async () => {
    const counts = { total: 200, active: 140, inactive: 60 };
    bffFetchJsonMock.mockResolvedValueOnce(counts);

    const result = await fetchAppointmentCounts();

    expect(bffFetchJsonMock).toHaveBeenCalledTimes(1);
    expect(bffFetchJsonMock).toHaveBeenCalledWith(
      "/apae-geral/api/appointments/counts",
    );
    expect(result).toEqual(counts);
  });
});
