import { createBaseApi } from "@/lib/axios";
import { AxiosError } from "axios";
import { NextResponse } from "next/server";

export const dynamic = "force-dynamic";

export async function GET() {
  try {
    const api = await createBaseApi();
    const response = await api.get("/appointments/counts");

    return NextResponse.json(response.data, { status: 200 });
  } catch (error) {
    if (error instanceof AxiosError) {
      return NextResponse.json(
        { message: error.response?.data?.message || "Erro ao buscar totais de agendamentos" },
        { status: error.response?.status || 500 }
      );
    }
    return NextResponse.json({ message: "Erro interno do servidor" }, { status: 500 });
  }
}
