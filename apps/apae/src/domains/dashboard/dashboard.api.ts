import type { TodayAppointment } from '@/domains/appointments/types/appointments.types';
import type { AppointmentCounts } from './dashboard.types';
import { Page } from '@/lib/pagination';

import { bffFetchJson } from '@/lib/bff-client';
import { listTodayAppointment } from '@/domains/appointments/appointments.api';

export async function fetchTodayAppointments(date: string): Promise<Page<TodayAppointment>> {
  return listTodayAppointment(date);
}

export async function fetchAppointmentCounts(): Promise<AppointmentCounts> {
  return bffFetchJson<AppointmentCounts>("/apae-geral/api/appointments/counts");
}

export async function fetchPatientsWithAbsences(): Promise<Set<string>> {
  const ids = await bffFetchJson<string[]>(
    `/apae-geral/api/patients/absence-alert-ids?minAbsences=3`
  );

  return new Set(ids);
}
