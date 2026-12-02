import { createBaseApi } from "@/lib/axios";
import { handleBffRouteError } from "@/lib/bff-route-error";
import { disorderFormSchema } from "@/domains/disorders/disorders.schema";
import { NextResponse } from "next/server";
import { AxiosError } from "axios";

export async function POST(request: Request) {
  try {
    const body = await request.json();

    const validation = disorderFormSchema.safeParse(body);
    if (!validation.success) {
      return NextResponse.json(
        {
          message: "Dados inválidos.",
          errors: validation.error.flatten().fieldErrors,
        },
        { status: 400 }
      );
    }

    const api = await createBaseApi();

    const payload = validation.data;
    if (payload && payload.name && payload.name.length > 0) {
      payload.name = payload.name.charAt(0).toUpperCase() + payload.name.slice(1);
    }

    const { data } = await api.post("/disorders", payload);

    return NextResponse.json(data, { status: 201 });

  } catch (error) {
    if (error instanceof AxiosError && error.response?.status === 409) {
      return NextResponse.json(
        { message: "Transtorno já existente, prosseguindo." },
        { status: 200 }
      );
    }

    return handleBffRouteError(error, "Erro inesperado ao criar dados");
  }
}

export async function GET() {
  try {
    const api = await createBaseApi();
    const { data } = await api.get("/disorders");
    return NextResponse.json(data);
  } catch (error) {
    return handleBffRouteError(error, "Erro ao buscar transtornos.");
  }
}
