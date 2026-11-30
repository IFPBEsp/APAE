import type { Page } from "@playwright/test";

type PatientSummary = {
  id: string;
  cpf: string;
};

type PatientSearchResponse = {
  content?: PatientSummary[];
};

const apiURL = process.env.E2E_API_URL ?? "http://localhost:8090/apae-geral/api";

function normalizeCpf(cpf: string): string {
  return cpf.replace(/\D/g, "");
}

async function getSessionToken(page: Page): Promise<string> {
  const session = (await page.context().cookies()).find(
    (cookie) => cookie.name === "session",
  );

  if (!session) {
    throw new Error("Cookie de sessão não encontrado para a limpeza E2E.");
  }

  try {
    const { accessToken } = JSON.parse(decodeURIComponent(session.value)) as {
      accessToken?: unknown;
    };

    if (typeof accessToken !== "string" || !accessToken) {
      throw new Error("accessToken ausente");
    }

    return accessToken;
  } catch {
    throw new Error("Não foi possível extrair o accessToken do cookie de sessão E2E.");
  }
}

/**
 * Remove logicamente o paciente criado pelo cenário. A API é usada diretamente
 * porque o BFF não retorna o ID no cadastro nem expõe a exclusão lógica.
 */
export async function cleanupPatient(
  page: Page,
  patient: { name: string; cpf: string },
): Promise<void> {
  const accessToken = await getSessionToken(page);
  const headers = { Authorization: `Bearer ${accessToken}` };
  const searchURL = new URL(`${apiURL}/patients`);
  searchURL.searchParams.set("name", patient.name);

  const searchResponse = await fetch(searchURL, { headers });
  if (!searchResponse.ok) {
    throw new Error(
      `Não foi possível buscar o paciente para limpeza E2E (${searchResponse.status}).`,
    );
  }

  const result = (await searchResponse.json()) as PatientSearchResponse;
  const patientId = result.content?.find(
    (candidate) => normalizeCpf(candidate.cpf) === normalizeCpf(patient.cpf),
  )?.id;

  if (!patientId) {
    return;
  }

  const deleteResponse = await fetch(`${apiURL}/patients/${patientId}`, {
    method: "PATCH",
    headers,
  });

  if (!deleteResponse.ok) {
    throw new Error(
      `Não foi possível remover o paciente E2E (${deleteResponse.status}).`,
    );
  }
}
