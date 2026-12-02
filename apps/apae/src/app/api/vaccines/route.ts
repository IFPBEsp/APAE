import { createBaseApi } from "@/lib/axios";
import { handleBffRouteError } from "@/lib/bff-route-error";
import { NextRequest, NextResponse } from "next/server";
import { AxiosError } from "axios";

export async function POST(request: Request) {
    try {
        const body = await request.json();
        const api = await createBaseApi();
        const { data } = await api.post("/vaccines", body);
        
        return NextResponse.json(data, { status: 201 });
    } catch (error) {
        if (error instanceof AxiosError && error.response?.status === 409) {
            return NextResponse.json({ message: "Vacina já existe" }, { status: 200 });
        }

        return handleBffRouteError(error, "Erro inesperado ao criar vacina");
    }
}

export async function GET(request: NextRequest) {
    try {
        const api = await createBaseApi();
        const { searchParams } = new URL(request.url);
        const params: Record<string, string> = {};

        const name = searchParams.get("name");
        const page = searchParams.get("page");
        const size = searchParams.get("size");

        if (name !== null) params.name = name;
        if (page !== null) params.page = page;
        if (size !== null) params.size = size;

        const { data } = await api.get("/vaccines", { params });
        return NextResponse.json(data);
    } catch (error) {
        return handleBffRouteError(error, "Erro ao buscar a lista de vacinas.", {
            apiMessageFallback: "Erro ao buscar vacinas",
            onUnexpectedError: (error) => {
                const message = error instanceof Error ? error.message : "Erro desconhecido";
                console.error("Erro ao buscar vacinas:", message);
            },
        });
    }
}
