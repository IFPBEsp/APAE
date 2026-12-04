"use client";

import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { toast } from "react-toastify";
import {
  getProfessionalDocuments,
  removeProfessionalDocument,
} from "@/domains/professional/professional.api";
import type { DocumentWithUrl } from "@/domains/documents/documents.types";

interface DocumentState {
  professionalId: string;
  documents: DocumentWithUrl[];
  loading: boolean;
  error: string | null;
}

const EMPTY_DOCUMENTS: DocumentWithUrl[] = [];

export function useProfessionalDocuments(
  professionalId?: string,
  loadErrorMessage = "Erro desconhecido",
) {
  const [state, setState] = useState<DocumentState | null>(null);
  const requests = useRef<{ professionalId: string; sequence: number } | null>(null);
  const [removingIds, setRemovingIds] = useState<Set<string>>(new Set());
  const [removeModalOpen, setRemoveModalOpen] = useState(false);
  const [docToRemove, setDocToRemove] = useState<DocumentWithUrl | null>(null);

  const refreshDocuments = useCallback(async () => {
    const current = requests.current;
    if (!current || current.professionalId !== professionalId) return;

    const sequence = ++current.sequence;

    setState((previous) => ({
      professionalId,
      documents: previous?.professionalId === professionalId ? previous.documents : EMPTY_DOCUMENTS,
      loading: true,
      error: null,
    }));

    let documents = EMPTY_DOCUMENTS;
    let error: string | null = null;
    try {
      documents = (await getProfessionalDocuments<DocumentWithUrl[]>(professionalId)) ?? EMPTY_DOCUMENTS;
    } catch (cause) {
      error = cause instanceof Error ? cause.message : loadErrorMessage;
    }

    if (requests.current === current && current.sequence === sequence) {
      setState({ professionalId, documents, loading: false, error });
    }
  }, [professionalId, loadErrorMessage]);

  useEffect(() => {
    if (!professionalId) return;

    requests.current = { professionalId, sequence: 0 };
    void refreshDocuments();

    return () => {
      requests.current = null;
    };
  }, [professionalId, refreshDocuments]);

  const currentState = state?.professionalId === professionalId ? state : null;
  const documents = currentState?.documents ?? EMPTY_DOCUMENTS;
  const groupedDocs = useMemo(() => ({
    curriculum: documents.find((doc) => doc.type === "CURRICULUM"),
    volunteer: documents.find((doc) => doc.type === "VOLUNTEER_AGREEMENT"),
    attachments: documents.filter((doc) => doc.type === "ATTACHMENTANY"),
    photo: documents.find((doc) => doc.type === "PHOTO"),
  }), [documents]);

  function openRemoveModal(doc: DocumentWithUrl) {
    setDocToRemove(doc);
    setRemoveModalOpen(true);
  }

  async function confirmRemove() {
    const current = requests.current;
    if (!professionalId || !docToRemove || current?.professionalId !== professionalId) return;

    const documentId = String(docToRemove.id);
    setRemovingIds((previous) => new Set(previous).add(documentId));

    try {
      await removeProfessionalDocument(professionalId, docToRemove.id);
      if (requests.current !== current) return;

      await refreshDocuments();
      setRemoveModalOpen(false);
      setDocToRemove(null);
    } catch (cause) {
      toast.error(cause instanceof Error ? cause.message : "Erro ao remover documento");
    } finally {
      setRemovingIds((previous) => {
        const next = new Set(previous);
        next.delete(documentId);
        return next;
      });
    }
  }

  return {
    documents,
    loading: currentState?.loading ?? Boolean(professionalId),
    error: currentState?.error ?? null,
    groupedDocs,
    removingIds,
    removeModalOpen,
    setRemoveModalOpen,
    docToRemove,
    isConfirmBusy: !!docToRemove && removingIds.has(String(docToRemove.id)),
    openRemoveModal,
    confirmRemove,
    refreshDocuments,
  };
}
