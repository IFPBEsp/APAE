import { AxiosError } from "axios";
import { NextResponse } from "next/server";

export function handleBffRouteError(
  error: unknown,
  fallbackMessage: string,
  options?: {
    apiMessageFallback: string;
    onUnexpectedError?: (error: unknown) => void;
  },
): NextResponse {
  if (error instanceof AxiosError) {
    const { data, status } = error.response ?? {};
    const body = options
      ? { message: data?.message || options.apiMessageFallback }
      : data || { message: error.message };

    return NextResponse.json(body, { status: status || 500 });
  }

  options?.onUnexpectedError?.(error);
  return NextResponse.json({ message: fallbackMessage }, { status: 500 });
}
