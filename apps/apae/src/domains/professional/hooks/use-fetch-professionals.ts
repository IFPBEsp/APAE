"use client";

import { getAllProfessionals } from "@/domains/professional/professional.api";
import { Professional } from "@/domains/professional/professional.types";
import { useEffect, useState } from "react";
import { toast } from "react-toastify";

interface PaginatedResponse<T> {
  content: T[];
  totalPages: number;
  totalElements: number;
}

export function useFetchProfessionals(active: boolean) {
  const [professionals, setProfessionals] = useState<Professional[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    async function fetchProfessionals() {
      try {
        setLoading(true);
        setError(null);

        const data = await getAllProfessionals<PaginatedResponse<Professional>>(active);

        setProfessionals(data.content);
      } catch (err) {
        const msg = err instanceof Error ? err.message : "Erro desconhecido";
        setError(msg);
        toast.error(msg);
      } finally {
        setLoading(false);
      }
    }

    void fetchProfessionals();
  }, [active]);

  return { professionals, loading, error, setProfessionals };
}
