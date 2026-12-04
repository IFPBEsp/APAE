import { useState } from "react";
import { toast } from "react-toastify";
import { justifyAbsence, uploadJustificationDocument } from "@/domains/absences/absences.api";

export function useJustifyAbsence() {
  const [justifyingAbsence, setJustifyingAbsence] = useState<{
    id: string;
    patientId: string;
  } | null>(null);
  const [justificationText, setJustificationText] = useState("");
  const [isSubmittingJustification, setIsSubmittingJustification] =
    useState(false);
  const [file, setFile] = useState<File | null>(null);

  const handleJustifyAbsence = async () => {
    if (!justifyingAbsence || !justificationText.trim()) return;
    try {
      setIsSubmittingJustification(true);
      let documentId: string | null = null;

      if (file) {
        documentId = await uploadJustificationDocument(
          justifyingAbsence.patientId,
          file,
        );
      }

      await justifyAbsence(justifyingAbsence.id, justificationText, documentId);

      setJustifyingAbsence(null);
      setJustificationText("");
      setFile(null);
      window.location.reload();
    } catch (error: unknown) {
      console.error("Erro ao justificar falta:", error);
      toast.error(
        error instanceof Error ? error.message : "Erro ao justificar falta.",
      );
    } finally {
      setIsSubmittingJustification(false);
    }
  };

  return {
    justifyingAbsence,
    setJustifyingAbsence,
    justificationText,
    setJustificationText,
    isSubmittingJustification,
    file,
    setFile,
    handleJustifyAbsence,
  };
}
