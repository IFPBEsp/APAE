'use client';

import { InfoCard } from '@/components/shared/InfoCard';
import type { TodayAppointment } from '@/domains/appointments/types/appointments.types';
import type { AppointmentCounts } from '../dashboard.types';
import { Users, UserRoundCheck, UserRoundX } from 'lucide-react';

interface DashboardSummaryCardsProps {
  todayAppointments: TodayAppointment[];
  appointmentCounts: AppointmentCounts;
}

export function DashboardSummaryCards({
  todayAppointments,
  appointmentCounts,
}: DashboardSummaryCardsProps) {
  return (
    <div className="mb-4 grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
      <InfoCard
        title="Agendados pro dia"
        icon={Users}
        value={todayAppointments.length}
        subtitle={`${todayAppointments.filter((a) => a.performed).length} realizados`}
        titleClassName="text-[#0D4F97]"
        valueClassName="text-[#0D4F97]"
      />
      <InfoCard
        title="Todos os agendamentos"
        icon={Users}
        value={appointmentCounts.total}
        titleClassName="text-[#0D4F97]"
        valueClassName="text-[#0D4F97]"
      />
      <InfoCard
        title="Ativos"
        icon={UserRoundCheck}
        value={appointmentCounts.active}
        titleClassName="text-[#0D4F97]"
        valueClassName="text-[#0D4F97]"
      />
      <InfoCard
        title="Inativos"
        icon={UserRoundX}
        value={appointmentCounts.inactive}
        titleClassName="text-[#0D4F97]"
        valueClassName="text-[#0D4F97]"
      />
    </div>
  );
}
