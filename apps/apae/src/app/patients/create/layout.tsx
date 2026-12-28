"use client";

import { MembersRegisterProvider } from "@/domains/patients/hooks/use-members-register-context";
import { PageOrchestrator } from "@/domains/patients/components/orchestrator";
import { VaccinesProvider } from "@/domains/vaccines/use-vaccines";
import { useMembersRegisterContext, MembersRegisterStep } from "@/domains/patients/hooks/use-members-register-context";
import { CheckCircle2, Circle } from "lucide-react";
import { DisordersProvider } from "@/domains/disorders/use-disorders";
import { SidebarSteps } from "@/components/shared/SidebarSteps";
import { LogoPanel } from "@/components/shared/LogoPanel";

function MobileStepIndicator() {
  const { state: { step } } = useMembersRegisterContext();

  const stepsList = [
    { id: MembersRegisterStep.PERSONAL, label: "Dados Pessoais", shortLabel: "Pessoal" },
    { id: MembersRegisterStep.KINSHIPS, label: "Parentesco", shortLabel: "Parentes" },
    { id: MembersRegisterStep.ADDRESS, label: "Endereço", shortLabel: "Endereço" },
    { id: MembersRegisterStep.ADDITIONALS, label: "Saúde & Social", shortLabel: "Saúde" },
    { id: MembersRegisterStep.GUARDIAN, label: "Responsável", shortLabel: "Resp." },
    { id: MembersRegisterStep.PROFILE, label: "Perfil & Documentos", shortLabel: "Perfil" },
  ];

  const currentStepIndex = stepsList.findIndex((s) => s.id === step);

  return (
    <div className="xl:hidden bg-[#0D4F97] px-4 py-3">
      <div className="flex items-center justify-between">
        {stepsList.map((s, index) => {
          const isCompleted = index < currentStepIndex;
          const isCurrent = index === currentStepIndex;

          return (
            <div key={s.id} className="flex flex-col items-center gap-1">
              {isCompleted ? (
                <CheckCircle2 className="w-5 h-5 text-green-400" />
              ) : isCurrent ? (
                <div className="w-5 h-5 rounded-full bg-white flex items-center justify-center text-[#0D4F97] text-xs font-bold">{index + 1}</div>
              ) : (
                <Circle className="w-5 h-5 text-blue-300" />
              )}
              <span className={`text-[10px] ${isCurrent ? "text-white font-semibold" : "text-blue-200"}`}>
                {s.shortLabel}
              </span>
            </div>
          );
        })}
      </div>
      <div className="mt-2 text-center">
        <p className="text-sm text-white font-semibold">
          {stepsList[currentStepIndex]?.label}
        </p>
      </div>
    </div>
  );
}

export default function MembersRegisterLayout({
  children,
}: {
  readonly children: React.ReactNode;
}) {
  return (
    <MembersRegisterProvider>
      <VaccinesProvider>
        <DisordersProvider>
          <PageOrchestrator>
            <div className="h-[calc(100dvh-7rem)] rounded-lg mx-2 sm:mx-4 md:mx-10 grid grid-cols-1 xl:grid-cols-[1fr_2fr] bg-white antialiased overflow-hidden">
              <div className="hidden xl:flex w-full h-full border-r border-gray-200">
                <SidebarSteps />
              </div>
              <div className="flex flex-col w-full h-full bg-[#F4F4F4] overflow-y-auto">
                <LogoPanel
                  className="xl:hidden py-3 rounded-t-lg"
                  logoClassName="max-w-[64px] sm:max-w-[80px]"
                />
                <MobileStepIndicator />
                <div className="flex-1 p-4 sm:p-6 md:p-8 overflow-y-auto">
                  <h1 className="hidden xl:block text-2xl font-bold text-blue-900 mb-4">
                    Cadastro de pessoas
                  </h1>
                  {children}
                </div>
              </div>
            </div>
          </PageOrchestrator>
        </DisordersProvider>
      </VaccinesProvider>
    </MembersRegisterProvider>
  );
}
