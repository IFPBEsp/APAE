import { createBaseApi } from "@/lib/axios";
import { handleBffRouteError } from "@/lib/bff-route-error";
import { AxiosError } from "axios";
import { NextResponse } from "next/server";

export const dynamic = "force-dynamic";

export async function GET(
  _request: Request,
  { params }: { params: Promise<{ id: string }> },
) {
  try {
    const { id } = await params;
    const api = await createBaseApi();
    const { data } = await api.get(`/patients/${id}/annual-registry/years`);

    return NextResponse.json(data, { status: 200 });
  } catch (error) {
    if (error instanceof AxiosError && error.response?.status === 404) {
      return NextResponse.json([], { status: 200 });
    }

    return handleBffRouteError(error, "Erro interno do servidor", {
      apiMessageFallback:
        error instanceof AxiosError && error.response
          ? "Erro ao buscar anos"
          : "Erro interno do servidor",
    });
  }
}
