import { describe, it, expect } from "vitest";
import { renderHook, act } from "@testing-library/react";

import type { Appointment } from "@/domains/appointments/types/appointments.types";
import { useAppointmentFilters } from "./use-appointment-filters";

interface MockAppointmentOverrides {
  id: string;
  initialDate: string;
  patientName: string;
  professionalName: string;
  area?: string | null;
  isActive: boolean;
}

function makeAppointment({
  id,
  initialDate,
  patientName,
  professionalName,
  area,
  isActive,
}: MockAppointmentOverrides): Appointment {
  return {
    id,
    initialDate,
    endDate: "",
    frequencyDays: 7,
    hour: "09:00:00",
    isActive,
    creationDate: "2026-01-01T09:00:00",
    annualRegistration: {
      id: `reg-${id}`,
      bpc: "",
      diseases: null,
      familyIncome: 1500,
      year: "2026",
      endDate: "",
      disorders: { id: "dis-1", name: "TEA" },
      patient: {
        id: `pat-${id}`,
        fullName: patientName,
      },
    },
    professional: {
      id: `prof-${id}`,
      name: professionalName,
      email: `${id}@apae.org.br`,
      cpf: "000.000.000-00",
      phoneNumber: "(83) 99999-0000",
      professionalDocument: null,
      identityDocument: null,
      ativo: true,
      availabilities: [],
      address: {
        cep: "58135-000",
        city: "Esperança",
        state: "PB",
        neighborhood: "Centro",
        street: "Rua A",
        number: "10",
      },
      serviceArea: area
        ? { id: 1, area }
        : (area === null ? null : undefined),
    },
  } as unknown as Appointment;
}

const appointmentsFixture: Appointment[] = [
  makeAppointment({
    id: "1",
    initialDate: "2026-03-10",
    patientName: "Maria Silva",
    professionalName: "Dr. Carlos Souza",
    area: "Fisioterapia",
    isActive: true,
  }),
  makeAppointment({
    id: "2",
    initialDate: "2026-03-10",
    patientName: "Maria Silva",
    professionalName: "Dr. Carlos Souza",
    area: "Fisioterapia",
    isActive: false,
  }),
  makeAppointment({
    id: "3",
    initialDate: "2026-03-10",
    patientName: "João Pereira",
    professionalName: "Dra. Ana Lima",
    area: "Psicologia",
    isActive: true,
  }),
  makeAppointment({
    id: "4",
    initialDate: "2026-04-15",
    patientName: "Maria Silva",
    professionalName: "Dr. Carlos Souza",
    area: "Fisioterapia",
    isActive: true,
  }),
  makeAppointment({
    id: "5",
    initialDate: "2026-04-15",
    patientName: "Pedro Santos",
    professionalName: "Dra. Beatriz Costa",
    area: null,
    isActive: true,
  }),
  makeAppointment({
    id: "6",
    initialDate: "2026-04-20",
    patientName: "Lucas Almeida",
    professionalName: "Dr. Fernando Alves",
    area: undefined,
    isActive: false,
  }),
];

describe("useAppointmentFilters", () => {
  it("retorna todos os agendamentos e filtros vazios no estado inicial", () => {
    const { result } = renderHook(() => useAppointmentFilters(appointmentsFixture));

    expect(result.current.selectedDate).toBeUndefined();
    expect(result.current.selectedArea).toBe("");
    expect(result.current.selectedStatus).toBe("");
    expect(result.current.searchName).toBe("");
    expect(result.current.filteredAppointments).toHaveLength(appointmentsFixture.length);
  });

  describe("filtro isolado por data", () => {
    it("filtra apenas agendamentos cuja data inicial corresponde à data selecionada", () => {
      const { result } = renderHook(() => useAppointmentFilters(appointmentsFixture));

      act(() => {
        result.current.setSelectedDate(new Date(2026, 2, 10, 12, 0, 0));
      });

      expect(result.current.filteredAppointments.map((a) => a.id)).toEqual(["1", "2", "3"]);
    });

    it("retorna lista vazia quando não há agendamentos na data selecionada", () => {
      const { result } = renderHook(() => useAppointmentFilters(appointmentsFixture));

      act(() => {
        result.current.setSelectedDate(new Date(2026, 11, 25, 12, 0, 0));
      });

      expect(result.current.filteredAppointments).toEqual([]);
    });
  });

  describe("filtro isolado por nome (paciente ou profissional)", () => {
    it("filtra pelo nome do paciente", () => {
      const { result } = renderHook(() => useAppointmentFilters(appointmentsFixture));

      act(() => {
        result.current.setSearchName("João");
      });

      expect(result.current.filteredAppointments.map((a) => a.id)).toEqual(["3"]);
    });

    it("filtra pelo nome do profissional", () => {
      const { result } = renderHook(() => useAppointmentFilters(appointmentsFixture));

      act(() => {
        result.current.setSearchName("Beatriz");
      });

      expect(result.current.filteredAppointments.map((a) => a.id)).toEqual(["5"]);
    });

    it("busca pelo nome do paciente ou do profissional sem diferenciar maiúsculas e minúsculas", () => {
      const { result } = renderHook(() => useAppointmentFilters(appointmentsFixture));

      act(() => {
        result.current.setSearchName("mArIa sIlVa");
      });
      expect(result.current.filteredAppointments.map((a) => a.id)).toEqual(["1", "2", "4"]);

      act(() => {
        result.current.setSearchName("DR. CARLOS");
      });
      expect(result.current.filteredAppointments.map((a) => a.id)).toEqual(["1", "2", "4"]);

      act(() => {
        result.current.setSearchName("dra. ana lima");
      });
      expect(result.current.filteredAppointments.map((a) => a.id)).toEqual(["3"]);
    });
  });

  describe("filtro isolado por área", () => {
    it("filtra apenas agendamentos da área do profissional selecionada", () => {
      const { result } = renderHook(() => useAppointmentFilters(appointmentsFixture));

      act(() => {
        result.current.setSelectedArea("Psicologia");
      });

      expect(result.current.filteredAppointments.map((a) => a.id)).toEqual(["3"]);
    });

    it("lida corretamente com agendamentos cujo profissional não tem área", () => {
      const { result } = renderHook(() => useAppointmentFilters(appointmentsFixture));

      // Sem filtro de área, agendamentos com serviceArea null/undefined são mantidos
      expect(result.current.filteredAppointments.map((a) => a.id)).toContain("5");
      expect(result.current.filteredAppointments.map((a) => a.id)).toContain("6");

      // Com filtro de área ativo, agendamentos sem área são descartados sem lançar erro
      act(() => {
        result.current.setSelectedArea("Fisioterapia");
      });

      expect(result.current.filteredAppointments.map((a) => a.id)).toEqual(["1", "2", "4"]);
      expect(result.current.filteredAppointments.map((a) => a.id)).not.toContain("5");
      expect(result.current.filteredAppointments.map((a) => a.id)).not.toContain("6");
    });
  });

  describe("filtro isolado por status", () => {
    it('filtra apenas agendamentos ativos quando selectedStatus é "ativo"', () => {
      const { result } = renderHook(() => useAppointmentFilters(appointmentsFixture));

      act(() => {
        result.current.setSelectedStatus("ativo");
      });

      expect(result.current.filteredAppointments.map((a) => a.id)).toEqual(["1", "3", "4", "5"]);
      expect(result.current.filteredAppointments.every((a) => a.isActive)).toBe(true);
    });

    it('filtra apenas agendamentos inativos quando selectedStatus é "inativo"', () => {
      const { result } = renderHook(() => useAppointmentFilters(appointmentsFixture));

      act(() => {
        result.current.setSelectedStatus("inativo");
      });

      expect(result.current.filteredAppointments.map((a) => a.id)).toEqual(["2", "6"]);
      expect(result.current.filteredAppointments.every((a) => !a.isActive)).toBe(true);
    });
  });

  describe("combinação dos quatro filtros e limpar filtro", () => {
    it("aplica data, nome, área e status combinados simultaneamente", () => {
      const { result } = renderHook(() => useAppointmentFilters(appointmentsFixture));

      act(() => {
        result.current.setSelectedDate(new Date(2026, 2, 10, 12, 0, 0));
        result.current.setSearchName("maria");
        result.current.setSelectedArea("Fisioterapia");
        result.current.setSelectedStatus("ativo");
      });

      // id "2" falha no status (inativo), id "3" falha em nome e área, id "4" falha na data
      expect(result.current.filteredAppointments.map((a) => a.id)).toEqual(["1"]);
    });

    it("restaura todos os filtros ao estado inicial ao chamar clearFilter", () => {
      const { result } = renderHook(() => useAppointmentFilters(appointmentsFixture));

      act(() => {
        result.current.setSelectedDate(new Date(2026, 2, 10, 12, 0, 0));
        result.current.setSearchName("maria");
        result.current.setSelectedArea("Fisioterapia");
        result.current.setSelectedStatus("ativo");
      });

      expect(result.current.filteredAppointments).toHaveLength(1);

      act(() => {
        result.current.clearFilter();
      });

      expect(result.current.selectedDate).toBeUndefined();
      expect(result.current.selectedArea).toBe("");
      expect(result.current.selectedStatus).toBe("");
      expect(result.current.searchName).toBe("");
      expect(result.current.filteredAppointments).toHaveLength(appointmentsFixture.length);
    });
  });
});
