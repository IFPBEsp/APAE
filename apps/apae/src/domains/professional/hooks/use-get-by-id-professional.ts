import { useState, useEffect } from "react";
import { useParams } from "next/navigation";
import { getProfessionalById } from "@/domains/professional/professional.api";
import { Professional } from "@/domains/professional/professional.types";

export function useGetByIdProfessional() {
  const params = useParams();
  let id = params?.id;
  if (Array.isArray(id)) {
    id = id[0];
  }
  if (!id) {
    id = "";
  }

  const [professional, setProfessional] = useState<Professional | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!id) return;

    async function fetchProfessional(professionalId: string) {
      setLoading(true);
      setError(null);

      try {
        const data = await getProfessionalById<Professional>(professionalId);
        setProfessional(data);
      } catch (error) {
        setError(error instanceof Error && error.message ? error.message : "Erro desconhecido");
      } finally {
        setLoading(false);
      }
    }

    void fetchProfessional(id);
  }, [id]);

  return { professional, loading, error };
}
