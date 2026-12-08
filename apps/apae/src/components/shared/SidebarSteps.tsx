"use client";

import {
  useMembersRegisterContext,
  MembersRegisterStep,
} from "@/domains/patients/hooks/use-members-register-context";
import { Check } from "lucide-react";
import { LogoPanel } from "@/components/shared/LogoPanel";
import { cn } from "@/lib/utils";

const stepsList = [
  { id: MembersRegisterStep.PERSONAL, label: "Dados Pessoais" },
  { id: MembersRegisterStep.KINSHIPS, label: "Parentesco" },
  { id: MembersRegisterStep.GUARDIAN, label: "Responsável" },
  { id: MembersRegisterStep.ADDRESS, label: "Endereço" },
  { id: MembersRegisterStep.ADDITIONALS, label: "Saúde & Social" },
  { id: MembersRegisterStep.PROFILE, label: "Perfil & Documentos" },
];

export function SidebarSteps() {
  const {
    state: { step },
  } = useMembersRegisterContext();
  const currentStepIndex = stepsList.findIndex((s) => s.id === step);

  return (
    <div className="flex flex-col w-full h-full bg-white px-8 py-8 overflow-y-auto">
      {/* my-auto centraliza na vertical sem cortar o topo quando falta altura */}
      <div className="my-auto flex flex-col items-center w-full">
        {/* A altura do logo acompanha a altura da tela, para sobrar espaço para as etapas */}
        <LogoPanel
          className="mb-8 2xl:mb-12"
          logoClassName="h-[clamp(88px,17vh,170px)] w-auto max-w-none"
        />

        <nav aria-label="Etapas do cadastro" className="w-full max-w-[300px]">
          <ol className="flex flex-col gap-2">
            {stepsList.map((s, index) => {
              const isCompleted = index < currentStepIndex;
              const isCurrent = index === currentStepIndex;

              return (
                <li
                  key={s.id}
                  aria-current={isCurrent ? "step" : undefined}
                  className={cn(
                    "flex items-center gap-3 rounded-lg px-4 py-2.5 font-semibold transition-colors duration-300",
                    isCurrent
                      ? "bg-[#0D4F97] text-white shadow-sm"
                      : "text-[#0D4F97]",
                  )}
                >
                  <span
                    className={cn(
                      "flex h-7 w-7 flex-shrink-0 items-center justify-center rounded-full text-xs font-bold",
                      isCurrent && "bg-white text-[#0D4F97]",
                      isCompleted && "bg-[#0D4F97] text-white",
                      !isCurrent && !isCompleted && "border-2 border-[#0D4F97]",
                    )}
                  >
                    {isCompleted ? (
                      <Check className="h-4 w-4" aria-hidden />
                    ) : (
                      index + 1
                    )}
                  </span>
                  <span>{s.label}</span>
                  {isCompleted && <span className="sr-only">(concluída)</span>}
                </li>
              );
            })}
          </ol>
        </nav>
      </div>
    </div>
  );
}
