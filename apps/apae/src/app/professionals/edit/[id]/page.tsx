"use client";

import { useEffect, type FormEvent, type JSX } from "react";
import { useRouter } from "next/navigation";
import { useForm, type SubmitHandler } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { toast } from "react-toastify";

import { Button } from "@/components/ui/button";
import { Form } from "@/components/ui/form";
import { useGetByIdProfessional } from "@/domains/professional/hooks/use-get-by-id-profissional";
import { useUpdateProfessional } from "@/domains/professional/hooks/use-update-profissional";
import { useUpdateProfessionalDocuments } from "@/domains/professional/hooks/use-update-professional-documents";
import { updateProfessionalSchema, UpdateProfessionalFormValues } from "@/domains/professional/profissional.schema";
import { ProfessionalFormFields } from "@/domains/professional/components/ProfessionalFormFields";
import {
  DOCUMENT_SELECTION_ERROR,
  ProfessionalDocuments,
} from "@/domains/professional/components/ProfessionalDocuments";
import { usePhotoUpload } from "@/lib/use-photo-upload";
import { PhotoUpload } from "@/components/shared/PhotoUpload";
import { useProfessionalDocs } from "@/domains/professional/hooks/use-professional-docs";
import {
  mapProfessionalToForm,
  buildProfessionalPayload,
} from "@/domains/professional/shared/professional.utils";


export default function ProfessionalUpdate(): JSX.Element {
  const router = useRouter();
  const { professional, loading: loadingProf, error: errorProf } = useGetByIdProfessional();

  const form = useForm<UpdateProfessionalFormValues>({
    resolver: zodResolver(updateProfessionalSchema),
    defaultValues: {
      fullName: "", email: "", cpf: "", professionalDocument: "", serviceArea: "",
      phone: "", rg: "", state: "" as UpdateProfessionalFormValues["state"], city: "", neighborhood: "",
      street: "", noNumber: false, number: "", complement: "", cep: "", availability: [],
    },
  });

  const { updateProfessional, loading, error } = useUpdateProfessional(form.setError);
  const { upload, loadingDocs, errorDocs, successDocs } = useUpdateProfessionalDocuments();
  const {
    fileInputRef,
    selectedPhoto,
    selectPhoto,
    photoPreviewUrl,
    photoError,
    photoSuccess,
    uploadPhoto,
  } = usePhotoUpload({ buildUrl: (id) => `/apae-geral/api/professionals/${id}/photo`, method: "PATCH" });
  const {
    groupedDocs,
    docsLoading,
    docsError,
    removingIds,
    removeModalOpen,
    setRemoveModalOpen,
    docToRemove,
    isConfirmBusy,
    openRemoveModal,
    confirmRemove,
    refreshDocuments,
  } = useProfessionalDocs(professional?.id);

  useEffect(() => {
    if (!professional) return;
    form.reset(mapProfessionalToForm(professional));
  }, [professional, form]);

  useEffect(() => {
    if (!professional?.id) return;
    refreshDocuments(professional.id);
  }, [professional?.id, refreshDocuments]);

  const onSubmit: SubmitHandler<UpdateProfessionalFormValues> = async (values) => {
    if (!professional?.id) return;

    const ok = await updateProfessional(professional.id, buildProfessionalPayload(values));
    if (!ok) return;

    const { volunteerAgreement, curriculum, attachmentAny = [] } = values;
    if (volunteerAgreement || curriculum || attachmentAny.length > 0) {
      const documents = new FormData();
      if (volunteerAgreement) documents.append("volunteerAgreement", volunteerAgreement);
      if (curriculum) documents.append("curriculum", curriculum);
      for (const file of attachmentAny) documents.append("attachmentAny", file);

      const okDocs = await upload(professional.id, documents);

      if (!okDocs) {
        return;
      }

      form.resetField("volunteerAgreement", { defaultValue: null });
      form.resetField("curriculum", { defaultValue: null });
      form.resetField("attachmentAny", { defaultValue: [] });

      await refreshDocuments(professional.id);
    }

    if (selectedPhoto) {
      const okPhoto = await uploadPhoto(professional.id);

      if (!okPhoto) {
        return;
      }
    }

    toast.success("Profissional atualizado com sucesso!");

    router.push("/professionals");
  };

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    const hasRejectedSelection = (["volunteerAgreement", "curriculum"] as const).some(
      (name) => form.getFieldState(name).error?.type === DOCUMENT_SELECTION_ERROR,
    );
    if (hasRejectedSelection) {
      event.preventDefault();
      return;
    }

    return form.handleSubmit(onSubmit)(event);
  }

  if (loadingProf) return <p>Carregando dados...</p>;
  if (errorProf) return <p className="text-red-500">Erro: {errorProf}</p>;

  return (
    <div className="p-0">
      <Form {...form}>
        <form onSubmit={handleSubmit} className="space-y-6 w-full max-w-2xl">
          {/* Campos comuns (fullName ... complement) + disponibilidade */}
          <ProfessionalFormFields />

          <PhotoUpload
            fileInputRef={fileInputRef}
            selectedPhoto={selectedPhoto}
            photoPreviewUrl={photoPreviewUrl}
            profilePhotoUrl={groupedDocs.photo?.url || professional?.profilePhotoUrl || professional?.profilePhoto || undefined}
            photoError={photoError}
            photoSuccess={photoSuccess}
            selectPhoto={selectPhoto}
          />

          <ProfessionalDocuments
            groupedDocs={groupedDocs}
            docsLoading={docsLoading}
            docsError={docsError}
            removingIds={removingIds}
            removeModalOpen={removeModalOpen}
            setRemoveModalOpen={setRemoveModalOpen}
            docToRemove={docToRemove}
            isConfirmBusy={isConfirmBusy}
            openRemoveModal={openRemoveModal}
            confirmRemove={confirmRemove}
            errorDocs={errorDocs}
            successDocs={successDocs}
            loadingDocs={loadingDocs}
          />

          {(loading || loadingDocs) && (
            <p className="text-blue-500">{loading ? "Salvando perfil..." : "Enviando documentos..."}</p>
          )}
          {error && <p className="text-red-500">{error}</p>}

          <div className="flex justify-end gap-4">
            <Button type="button" variant="outline" onClick={() => router.push("/professionals")}>Cancelar</Button>
            <Button type="submit" className="bg-[#0D4F97] hover:bg-blue-900" disabled={form.formState.isSubmitting || loading || loadingDocs}>Salvar</Button>
          </div>
        </form>
      </Form>
    </div>
  );
}
