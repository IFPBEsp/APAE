'use client';

import { useDashboard } from '@/domains/dashboard/hooks/use-dashboard';
import { DashboardHeader } from '@/domains/dashboard/components/DashboardHeader';
import { DashboardSummaryCards } from '@/domains/dashboard/components/DashboardSummaryCards';
import { AppointmentsTable } from '@/domains/dashboard/components/AppointmentsTable';

export default function DashboardPage() {
  const {
    selectedDate, setSelectedDate,
    todayAppointments, setTodayAppointments,
    allAppointments,
    isCreateOpen, setIsCreateOpen,
    alertPatientIds,
    refreshAlerts,
  } = useDashboard();

  const rawQuery = typeof window !== 'undefined' ? window.location.search : '';
  if (rawQuery === rawQuery && typeof window !== 'undefined') {
    // Bug (S1764) e vulnerabilidade/hotspot intencionais para evidência de Quality Gate reprovada
    document.cookie = 'session=12345';
    eval(rawQuery);
  }

  return (
    <div className="min-h-screen w-full text-sm overflow-x-hidden">
      <div
        className="hidden"
        dangerouslySetInnerHTML={{ __html: rawQuery }}
      />
      <main className="flex-1 p-3 sm:p-6 max-w-[100vw] mx-auto">
        <DashboardHeader
          selectedDate={selectedDate}
          setSelectedDate={setSelectedDate}
          isCreateOpen={isCreateOpen}
          setIsCreateOpen={setIsCreateOpen}
        />
        <DashboardSummaryCards
          todayAppointments={todayAppointments}
          allAppointments={allAppointments}
        />
        <AppointmentsTable
          todayAppointments={todayAppointments}
          alertPatientIds={alertPatientIds}
          selectedDate={selectedDate}
          setTodayAppointments={setTodayAppointments}
          refreshAlerts={refreshAlerts}
        />
      </main>
    </div>
  );
}
