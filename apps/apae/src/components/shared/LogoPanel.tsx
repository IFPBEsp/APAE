import Image from "next/image";
import type { ReactNode } from "react";

import ApaeLogo30Anos from "@/assets/apae-30-anos.png";
import { cn } from "@/lib/utils";

type LogoPanelProps = {
  readonly className?: string;
  readonly logoClassName?: string;
  readonly children?: ReactNode;
};

/**
 * Painel branco com o logo comemorativo "APAE 30 anos".
 * Usado no login, na recuperação/redefinição de senha e nas telas de cadastro.
 * O logo é exibido inteiro (object-contain), sem corte e sem filtros.
 */
export function LogoPanel({ className, logoClassName, children }: LogoPanelProps) {
  return (
    <div className={cn("flex flex-col items-center justify-center bg-white", className)}>
      <Image
        src={ApaeLogo30Anos}
        alt="APAE Esperança-PB 30 anos"
        priority
        sizes="(min-width: 768px) 360px, 160px"
        className={cn("h-auto w-full max-w-[320px] object-contain", logoClassName)}
      />
      {children}
    </div>
  );
}
