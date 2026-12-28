import { createBaseApi } from "@/lib/axios";
import { AxiosError } from "axios";
import { NextResponse } from "next/server";

export const dynamic = "force-dynamic";

export async function POST(
  request: Request,
  { params }: { params: Promise<{ id: string }> },
) {
  try {
    const { id } = await params;
    const body = await request.json();
    const api = await createBaseApi();
    const { data } = await api.post(`/patients/${id}/annual-registry`, body);

    return NextResponse.json(data, { status: 201 });
  } catch (error) {
    if (error instanceof AxiosError && error.response?.status === 409) {
      return NextResponse.json(
        { message: "Já existe um registro para este ano." },
        { status: 409 },
      );
    }

    if (error instanceof AxiosError && error.response) {
      const { data, status } = error.response;

      return NextResponse.json(
        {
          message: "Erro ao criar registro no backend",
          details: typeof data === "string" ? data : JSON.stringify(data) ?? "",
        },
        { status },
      );
    }

    return NextResponse.json(
      {
        message: "Erro interno de conexão.",
        details: error instanceof Error ? error.message : "Erro desconhecido",
      },
      { status: 500 },
    );
  }
}
