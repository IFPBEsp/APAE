'use client';

import { useEffect, useRef, useState } from 'react';
import { format } from 'date-fns';
import type { TodayAppointment } from '@/domains/appointments/types/appointments.types';
import type { AppointmentCounts } from '../dashboard.types';
import {
  fetchTodayAppointments,
  fetchAppointmentCounts,
} from '../dashboard.api';
import { useAbsenceAlerts } from '@/domains/absences/hooks/use-absence-alerts';

export function useDashboard() {
  const [selectedDate, setSelectedDate] = useState<Date>(new Date());
  const [todayAppointments, setTodayAppointments] = useState<TodayAppointment[]>([]);
  const [appointmentCounts, setAppointmentCounts] = useState<AppointmentCounts>({
    total: 0,
    active: 0,
    inactive: 0,
  });
  const [isCreateOpen, setIsCreateOpen] = useState(false);
  const { alertPatientIds, refreshAlerts } = useAbsenceAlerts();
  const lastFetchedDate = useRef<string | null>(null);

  useEffect(() => {
    const dateKey = format(selectedDate, 'yyyy-MM-dd');

    if (lastFetchedDate.current === dateKey) return;
    lastFetchedDate.current = dateKey;

    fetchTodayAppointments(dateKey)
      .then((page) => setTodayAppointments(page.content || []))
      .catch(console.error);

    fetchAppointmentCounts()
      .then(setAppointmentCounts)
      .catch(console.error);
  }, [selectedDate]);

  return {
    selectedDate,
    setSelectedDate,
    todayAppointments,
    setTodayAppointments,
    appointmentCounts,
    isCreateOpen,
    setIsCreateOpen,
    alertPatientIds,
    refreshAlerts,
  };
}
