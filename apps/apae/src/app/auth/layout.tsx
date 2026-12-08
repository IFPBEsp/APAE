"use client";

import { usePathname } from "next/navigation";
import { LogoPanel } from "@/components/shared/LogoPanel";

const AUTH_GRADIENT =
  "linear-gradient(180deg, #0D4F97 0%, #2A67AD 55%, #EDF3FB 100%)";

export default function AuthLayout({
  children,
}: {
  readonly children: React.ReactNode;
}) {
  const pathname = usePathname();
  if (pathname === '/auth/register' || pathname.startsWith('/auth/register/')) {
    return <>{children}</>;
  }

  return (
    <div className="min-h-screen md:h-screen w-full grid grid-cols-1 grid-rows-[auto_1fr] md:grid-cols-2 md:grid-rows-1 overflow-x-hidden">
      <LogoPanel
        className="py-6 md:py-0"
        logoClassName="max-w-[140px] sm:max-w-[180px] md:max-w-[300px] lg:max-w-[360px]"
      />

      <div
        className="flex items-center justify-center p-4 py-10 md:py-4"
        style={{ background: AUTH_GRADIENT }}
      >
        <div className="relative flex items-center justify-center">
          {children}
        </div>
      </div>
    </div>
  );
}
