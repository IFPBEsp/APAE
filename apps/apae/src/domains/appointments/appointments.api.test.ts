import { beforeEach, describe, expect, it, vi } from "vitest";
import type { Page } from "@/lib/pagination";
import type { AppointmentResponseDTO } from "./types/appointments.types";

const { bffFetchJsonMock } = vi.hoisted(() => ({ bffFetchJsonMock: vi.fn() }));

vi.mock("@/lib/bff-client", () => ({
  bffFetchJson: bffFetchJsonMock,
}));

import { getAllAppointments } from "./appointments.api";

function makeAppointment(index: number): AppointmentResponseDTO {
  return {
    id: `appt-${index}`,
  } as AppointmentResponseDTO;
}

function makePage(
  items: AppointmentResponseDTO[],
  pageNumber: number,
  totalPages: number,
  totalElements: number,
  last: boolean,
): Page<AppointmentResponseDTO> {
  return {
    content: items,
    totalElements,
    totalPages,
    size: items.length,
    length: items.length,
    number: pageNumber,
    first: pageNumber === 0,
    last,
    empty: items.length === 0,
  };
}

describe("getAllAppointments", () => {
  beforeEach(() => {
    bffFetchJsonMock.mockReset();
  });

  it("carrega todas as páginas sequencialmente preservando a ordem (100+100+50)", async () => {
    const page0Items = Array.from({ length: 100 }, (_, i) => makeAppointment(i));
    const page1Items = Array.from({ length: 100 }, (_, i) => makeAppointment(100 + i));
    const page2Items = Array.from({ length: 50 }, (_, i) => makeAppointment(200 + i));

    bffFetchJsonMock
      .mockResolvedValueOnce(makePage(page0Items, 0, 3, 250, false))
      .mockResolvedValueOnce(makePage(page1Items, 1, 3, 250, false))
      .mockResolvedValueOnce(makePage(page2Items, 2, 3, 250, true));

    const result = await getAllAppointments();

    expect(bffFetchJsonMock).toHaveBeenCalledTimes(3);
    expect(bffFetchJsonMock).toHaveBeenNthCalledWith(
      1,
      "/apae-geral/api/appointments?page=0&size=100",
    );
    expect(bffFetchJsonMock).toHaveBeenNthCalledWith(
      2,
      "/apae-geral/api/appointments?page=1&size=100",
    );
    expect(bffFetchJsonMock).toHaveBeenNthCalledWith(
      3,
      "/apae-geral/api/appointments?page=2&size=100",
    );

    expect(result.content).toHaveLength(250);
    expect(result.content[0].id).toBe("appt-0");
    expect(result.content[100].id).toBe("appt-100");
    expect(result.content[249].id).toBe("appt-249");
    expect(result.totalElements).toBe(250);
    expect(result.totalPages).toBe(1);
    expect(result.size).toBe(250);
    expect(result.length).toBe(250);
    expect(result.number).toBe(0);
    expect(result.first).toBe(true);
    expect(result.last).toBe(true);
    expect(result.empty).toBe(false);
  });

  it("retorna corretamente quando há apenas uma página", async () => {
    const items = [makeAppointment(1), makeAppointment(2)];
    bffFetchJsonMock.mockResolvedValueOnce(makePage(items, 0, 1, 2, true));

    const result = await getAllAppointments();

    expect(bffFetchJsonMock).toHaveBeenCalledTimes(1);
    expect(bffFetchJsonMock).toHaveBeenCalledWith(
      "/apae-geral/api/appointments?page=0&size=100",
    );
    expect(result.content).toEqual(items);
    expect(result.totalElements).toBe(2);
    expect(result.empty).toBe(false);
  });

  it("retorna página consolidada vazia quando não há registros", async () => {
    bffFetchJsonMock.mockResolvedValueOnce(makePage([], 0, 0, 0, true));

    const result = await getAllAppointments();

    expect(bffFetchJsonMock).toHaveBeenCalledTimes(1);
    expect(result.content).toEqual([]);
    expect(result.totalElements).toBe(0);
    expect(result.size).toBe(0);
    expect(result.length).toBe(0);
    expect(result.empty).toBe(true);
    expect(result.first).toBe(true);
    expect(result.last).toBe(true);
  });

  it("preserva totalElements informado pela API na primeira página", async () => {
    const items = [makeAppointment(1), makeAppointment(2)];
    bffFetchJsonMock.mockResolvedValueOnce(makePage(items, 0, 1, 42, true));

    const result = await getAllAppointments();

    expect(result.content).toHaveLength(2);
    expect(result.totalElements).toBe(42);
    expect(result.size).toBe(2);
    expect(result.length).toBe(2);
  });
});
