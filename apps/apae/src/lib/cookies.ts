"use server";

import { cookies } from "next/headers";
import { SESSION_COOKIE_NAME, SESSION_COOKIE_PATH } from "./session-cookie";

function sessionCookieOptions() {
  return {
    httpOnly: true,
    secure: process.env.NODE_ENV === "production",
    sameSite: "lax" as const,
    path: SESSION_COOKIE_PATH,
  };
}

export async function getTokenFromCookie(): Promise<string | null> {
  try {
    const cookieStore = await cookies();

    const sessionCookie = cookieStore.get(SESSION_COOKIE_NAME);

    if (sessionCookie?.value) {
      const sessionData = JSON.parse(sessionCookie.value);
      return sessionData.accessToken || null;
    }

    return null;
  } catch (error) {
    console.error("Erro ao obter token do cookie:", error);
    return null;
  }
}

export async function getRoleFromCookie(): Promise<string | null> {
  try {
    const cookieStore = await cookies();

    const sessionCookie = cookieStore.get(SESSION_COOKIE_NAME);

    if (!sessionCookie?.value) {
      return null;
    }

    const { accessToken } = JSON.parse(sessionCookie.value);
    const base64Url = accessToken.split(".")[1];
    const base64 = base64Url.replace(/-/g, "+").replace(/_/g, "/");
    const padded = base64 + "=".repeat((4 - (base64.length % 4)) % 4);
    const payload = JSON.parse(atob(padded));

    return typeof payload.role === "string" ? payload.role : null;
  } catch {
    return null;
  }
}

export async function removeSessionCookie(): Promise<void> {
  try {
    const cookieStore = await cookies();
    cookieStore.set(SESSION_COOKIE_NAME, "", {
      ...sessionCookieOptions(),
      maxAge: 0,
    });
  } catch (error) {
    console.error("Erro ao remover cookie de sessão:", error);
  }
}

export async function setSessionCookie(payload: {
  accessToken: string;
}, expiresAtSec?: number): Promise<void> {
  try {
    const cookieStore = await cookies();

    const options: ReturnType<typeof sessionCookieOptions> & {
      maxAge?: number;
      expires?: Date;
    } = sessionCookieOptions();

    if (expiresAtSec) {
      const now = Math.floor(Date.now() / 1000);
      const maxAge = expiresAtSec - now;
      if (maxAge > 0) {
        options.maxAge = maxAge;
        options.expires = new Date(expiresAtSec * 1000);
      }
    }

    cookieStore.set(SESSION_COOKIE_NAME, JSON.stringify(payload), options);
  } catch (error) {
    console.error("Erro ao definir cookie de sessão:", error);
  }
}
