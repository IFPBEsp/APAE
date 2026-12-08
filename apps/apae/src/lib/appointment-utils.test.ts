import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { getValidTimeSlots } from "./appointment-utils";

describe("getValidTimeSlots (#1111)", () => {
  const slots = ["08:00", "09:00", "10:00", "11:00", "14:00"];
  // Hoje: 2026-12-05 10:30 (horário local)
  const now = new Date(2026, 11, 5, 10, 30, 0);
  const today = new Date(2026, 11, 5);

  beforeEach(() => {
    vi.useFakeTimers();
    vi.setSystemTime(now);
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it("devolve todos os horários quando não há data", () => {
    expect(getValidTimeSlots(slots, undefined)).toEqual(slots);
  });

  it("devolve todos os horários quando a data não é hoje", () => {
    expect(getValidTimeSlots(slots, new Date(2026, 11, 6))).toEqual(slots);
    expect(getValidTimeSlots(slots, new Date(2026, 11, 4))).toEqual(slots);
  });

  it("remove horários passados mantendo apenas os futuros quando a data é hoje", () => {
    expect(getValidTimeSlots(slots, today)).toEqual(["11:00", "14:00"]);
  });

  it("remove o horário atual (igual ao minuto corrente)", () => {
    vi.setSystemTime(new Date(2026, 11, 5, 10, 0, 0));
    expect(getValidTimeSlots(slots, today)).toEqual(["11:00", "14:00"]);
  });

  it("mantém o horário em edição mesmo que já tenha passado", () => {
    expect(getValidTimeSlots(slots, today, "09:00")).toEqual([
      "09:00",
      "11:00",
      "14:00",
    ]);
  });

  it("mantém o horário em edição no formato com segundos (09:00:00)", () => {
    expect(getValidTimeSlots(slots, today, "09:00:00")).toEqual([
      "09:00",
      "11:00",
      "14:00",
    ]);
  });
});
