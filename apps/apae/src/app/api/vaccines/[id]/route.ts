import { createBaseApi } from "@/lib/axios";
import { handleBffRouteError } from "@/lib/bff-route-error";
import { NextResponse } from "next/server";

interface Params {
    params: Promise<{ id: string }>;
}

export async function GET(request: Request, { params }: Params) {
    try {
        const { id } = await params;
        const api = await createBaseApi();
        const { data } = await api.get(`/vaccines/${id}`);
        return NextResponse.json(data);
    } catch (error) {
        return handleBffRouteError(error, "Erro ao buscar dados.");
    }
}

export async function PUT(request: Request, { params }: Params) {
    try {
        const { id } = await params;
        const body = await request.json();
        const api = await createBaseApi();
        const { data } = await api.put(`/vaccines/${id}`, body);
        return NextResponse.json(data);
    } catch (error) {
        return handleBffRouteError(error, "Erro ao atualizar dados.");
    }
}

export async function DELETE(request: Request, { params }: Params) {
    try {
        const { id } = await params;
        const api = await createBaseApi();
        const { data } = await api.delete(`/vaccines/${id}`);
        return NextResponse.json(data);
    } catch (error) {
        return handleBffRouteError(error, "Erro ao excluir dados.");
    }
}
