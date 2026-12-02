import { useCallback, useMemo, useState } from "react";
import { toast } from "react-toastify";
import { getProfessionalDocuments, removeProfessionalDocument } from "@/domains/professional/profissional-service";
import { DocumentWithUrl } from "@/domains/documents/documents.types";

export function useProfessionalDocs(professionalId: string | undefined) {
  const [docs, setDocs] = useState<DocumentWithUrl[]>([]);
  const [docsLoading, setDocsLoading] = useState(false);
  const [docsError, setDocsError] = useState<string | null>(null);

  const [removingIds, setRemovingIds] = useState<Set<string>>(new Set());
  const [removeModalOpen, setRemoveModalOpen] = useState(false);
  const [docToRemove, setDocToRemove] = useState<DocumentWithUrl | null>(null);

  const refreshDocuments = useCallback(async (id: string) => {
    setDocsLoading(true);
    setDocsError(null);
    try {
      const data = await getProfessionalDocuments<DocumentWithUrl[]>(id);
      setDocs(data);
    } catch (e: unknown) {
      setDocsError((e as Error)?.message ?? "Erro ao carregar documentos");
    } finally {
      setDocsLoading(false);
    }
  }, []);

  const groupedDocs = useMemo(() => ({
    curriculum: docs.find((d) => d.type === "CURRICULUM"),
    volunteer: docs.find((d) => d.type === "VOLUNTEER_AGREEMENT"),
    attachments: docs.filter((d) => d.type === "ATTACHMENTANY"),
    photo: docs.find((d) => d.type === "PHOTO"),
  }), [docs]);

  function openRemoveModal(doc: DocumentWithUrl) {
    setDocToRemove(doc);
    setRemoveModalOpen(true);
  }

  async function confirmRemove() {
    if (!professionalId || !docToRemove) return;
    const idStr = String(docToRemove.id);
    setRemovingIds((prev) => new Set(prev).add(idStr));
    try {
      await removeProfessionalDocument(professionalId, docToRemove.id);
      await refreshDocuments(professionalId);
      setRemoveModalOpen(false);
      setDocToRemove(null);
    } catch (e: unknown) {
      toast.error(e instanceof Error ? e.message : "Erro ao remover documento");
    } finally {
      setRemovingIds((prev) => { const s = new Set(prev); s.delete(idStr); return s; });
    }
  }

  const isConfirmBusy = !!docToRemove && removingIds.has(String(docToRemove.id));

  return {
    docsLoading, docsError,
    groupedDocs,
    removingIds,
    removeModalOpen, setRemoveModalOpen,
    docToRemove,
    isConfirmBusy,
    openRemoveModal,
    confirmRemove,
    refreshDocuments,
  };
}
