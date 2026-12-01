import { useCallback } from "react";
import { bffFetch } from "@/lib/bff-client";
import type { MembersRegisterState } from "./types";
import {
  buildCreatePatientFormData,
  buildPatientPayload,
} from "@/domains/patients/shared/patient.utils";

export function useRegisterSubmission(
  state: MembersRegisterState,
  STORAGE_KEY: string,
) {
  return useCallback(
    async (id?: string) => {
      if (id) {
        const res = await bffFetch(`/apae-geral/api/patients/${id}`, {
          method: "PUT",
          body: JSON.stringify(buildPatientPayload(state)),
        });

        if (res.ok) {
          localStorage.removeItem(STORAGE_KEY);
        }

        const data = await res.json().catch(() => ({}));
        return { status: res.status, data };
      }

      const formData = buildCreatePatientFormData(state);

      if (state.address.proofOfAddress instanceof File) {
        formData.append("proof_of_address", state.address.proofOfAddress);
      }

      const res = await bffFetch("/apae-geral/api/patients", {
        method: "POST",
        body: formData,
      });

      if (res.ok) {
        localStorage.removeItem(STORAGE_KEY);
      }

      const data = await res.json().catch(() => ({}));
      return { status: res.status, data };
    },
    [state, STORAGE_KEY],
  );
}
