import { createBaseApi } from "@/lib/axios";
import { handleBffRouteError } from "@/lib/bff-route-error";
import { disorderFormSchema } from "@/domains/disorders/disorders.schema";
import { NextResponse } from "next/server";

interface IParams {
  params: Promise<{ id: string }>;
}

export async function GET(request: Request, { params }: IParams) {
  try {
    const { id } = await params;
    const api = await createBaseApi();
    const { data } = await api.get(`/disorders/${id}`);
    return NextResponse.json(data);
  } catch (error) {
    return handleBffRouteError(error, "Erro ao buscar dados.");
  }
}

export async function PUT(request: Request, { params }: IParams) {
  try {
    const { id } = await params;
    const body = await request.json();
    const validation = disorderFormSchema.safeParse(body);
    if (!validation.success) return NextResponse.json({ errors: validation.error.flatten() }, { status: 400 });

    const api = await createBaseApi();

    const payload = validation.data;
    if (payload && payload.name && payload.name.length > 0) {
      payload.name = payload.name.charAt(0).toUpperCase() + payload.name.slice(1);
    }

    const { data } = await api.put(`/disorders/${id}`, payload);
    return NextResponse.json(data);
  } catch (error) {
    return handleBffRouteError(error, "Erro ao atualizar dados.");
  }
}

export async function DELETE(request: Request, { params }: IParams) {
  try {
    const { id } = await params;
    const api = await createBaseApi();
    const { data } = await api.delete(`/disorders/${id}`);
    return NextResponse.json(data);
  } catch (error) {
    return handleBffRouteError(error, "Erro ao excluir dados.");
  }
}
