import { LogoPanel } from "@/components/shared/LogoPanel";
import { Nunito } from "next/font/google";

const nunito = Nunito({
  subsets: ["latin"],
  weight: ["400", "600", "700", "900"],
});

export default function Layout({
  children,
}: {
  readonly children: React.ReactNode;
}) {
  return (
      <div className="relative m-2 rounded-lg mx-6 md:h-[calc(100dvh-8.5rem)] grid grid-cols-1 md:grid-cols-[1fr_2fr] bg-white antialiased overflow-hidden">
          <div
            className={`flex flex-col w-full h-full justify-center text-center text-[#0D4F97] font-bold px-8 py-8 border-b md:border-b-0 md:border-r border-gray-200 md:overflow-y-auto ${nunito.className}`}
          >
            <LogoPanel
              className="mb-8"
              logoClassName="h-[clamp(88px,20vh,200px)] w-auto max-w-none"
            />
            <h1 className="text-3xl lg:text-4xl">BEM-VINDO</h1>
            <p className="text-xl lg:text-2xl mt-6 max-w-md mx-auto">
              Informe seus dados ao lado para fazer parte da nossa
              associação.
            </p>
          </div>

          <div className="relative flex flex-col w-full h-full p-8 bg-muted overflow-y-auto" style={{ backgroundColor: "#F5F5F5" }}>
            <h1 className="text-2xl font-bold text-blue-900 mb-4">
              Cadastro de Profissional
            </h1>
            {children}
          </div>
        </div>
  );
}