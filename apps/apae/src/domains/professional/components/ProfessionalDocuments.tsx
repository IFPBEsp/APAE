"use client";

import { useState } from "react";
import { useFormContext, useWatch } from "react-hook-form";
import { Trash2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { DocumentUpload } from "@/components/shared/DocumentUpload";
import {
  FormControl,
  FormDescription,
  FormField,
  FormItem,
  FormLabel,
  FormMessage,
} from "@/components/ui/form";
import {
  AlertDialog, AlertDialogAction, AlertDialogCancel,
  AlertDialogContent, AlertDialogDescription,
  AlertDialogFooter, AlertDialogHeader, AlertDialogTitle,
} from "@/components/ui/alert-dialog";
import { DocumentWithUrl } from "@/domains/documents/documents.types";
import type { UpdateProfessionalFormValues } from "@/domains/professional/professional.schema";
import {
  ALLOWED_DOCUMENT_ACCEPT,
  DOCUMENT_FORMAT_HINT,
} from "@/schemas/shared/document.schema";

export const DOCUMENT_SELECTION_ERROR = "documentSelection";

function ProfessionalDocumentField({
  name,
  label,
  disabled,
}: {
  name: "volunteerAgreement" | "curriculum";
  label: string;
  disabled: boolean;
}) {
  const { control, setValue, setError, clearErrors } =
    useFormContext<UpdateProfessionalFormValues>();
  const [uploadKey, setUploadKey] = useState(0);

  return (
    <FormField
      control={control}
      name={name}
      render={({ field, fieldState }) => (
        <FormItem>
          <DocumentUpload
            key={uploadKey}
            id={field.name}
            label={label}
            file={field.value}
            externalError={fieldState.error?.message}
            disabled={disabled}
            onFileChange={(file) => {
              setValue(name, file, { shouldDirty: true, shouldValidate: file !== null });
            }}
            onErrorChange={(message) => {
              if (message) {
                setError(name, { type: DOCUMENT_SELECTION_ERROR, message });
              } else {
                clearErrors(name);
              }
            }}
          />
          {fieldState.error?.type === DOCUMENT_SELECTION_ERROR && (
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={disabled}
              onClick={() => {
                clearErrors(name);
                setUploadKey((key) => key + 1);
              }}
            >
              Limpar seleção
            </Button>
          )}
        </FormItem>
      )}
    />
  );
}

interface ProfessionalDocumentsProps {
  groupedDocs: {
    curriculum?: DocumentWithUrl;
    volunteer?: DocumentWithUrl;
    attachments: DocumentWithUrl[];
  };
  docsLoading: boolean;
  docsError: string | null;
  removingIds: Set<string>;
  removeModalOpen: boolean;
  setRemoveModalOpen: (open: boolean) => void;
  docToRemove: DocumentWithUrl | null;
  isConfirmBusy: boolean;
  openRemoveModal: (doc: DocumentWithUrl) => void;
  confirmRemove: () => void;
  errorDocs?: string | null;
  successDocs?: boolean;
  loadingDocs?: boolean;
}

export function ProfessionalDocuments({
  groupedDocs, docsLoading, docsError,
  removingIds, removeModalOpen, setRemoveModalOpen,
  docToRemove, isConfirmBusy, openRemoveModal, confirmRemove,
  errorDocs, successDocs, loadingDocs,
}: ProfessionalDocumentsProps) {
  const { control, setValue, formState: { errors, isSubmitting } } =
    useFormContext<UpdateProfessionalFormValues>();
  const [volunteerAgreement, curriculum, attachmentAny] = useWatch({
    control,
    name: ["volunteerAgreement", "curriculum", "attachmentAny"],
  });
  const uploadsDisabled = Boolean(loadingDocs || docsLoading || isSubmitting);
  const hasAnyUpload = volunteerAgreement || curriculum || attachmentAny?.length;
  const hasDocumentErrors = errors.volunteerAgreement || errors.curriculum || errors.attachmentAny;

  return (
    <div className="space-y-4">
      <AlertDialog open={removeModalOpen} onOpenChange={setRemoveModalOpen}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>Você tem certeza?</AlertDialogTitle>
            <AlertDialogDescription>
              Esta ação irá remover o anexo{" "}
              <span className="font-medium">{docToRemove?.name ?? "selecionado"}</span>
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={isConfirmBusy}>Cancelar</AlertDialogCancel>
            <AlertDialogAction
              className="border border-input bg-background text-foreground hover:bg-accent hover:text-accent-foreground"
              onClick={confirmRemove}
              disabled={isConfirmBusy}
            >
              {isConfirmBusy ? "Removendo..." : "Remover"}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>

      <div className="rounded-md border p-4 space-y-2">
        <p className="text-base font-semibold">Documentos já anexados</p>
        {docsLoading ? (
          <p className="text-sm text-gray-600">Carregando documentos...</p>
        ) : docsError ? (
          <p className="text-sm text-red-500">{docsError}</p>
        ) : (
          <div className="text-sm text-gray-700 space-y-2">
            <p>
              <span className="font-medium">Termo do voluntário: </span>
              {groupedDocs.volunteer
                ? <a className="text-[#0D4F97] hover:underline" href={groupedDocs.volunteer.url} target="_blank" rel="noreferrer">Visualizar</a>
                : <span className="text-gray-500">não enviado</span>}
            </p>
            <p>
              <span className="font-medium">Currículo: </span>
              {groupedDocs.curriculum
                ? <a className="text-[#0D4F97] hover:underline" href={groupedDocs.curriculum.url} target="_blank" rel="noreferrer">Visualizar</a>
                : <span className="text-gray-500">não enviado</span>}
            </p>
            <div>
              <p>
                <span className="font-medium">Anexos: </span>
                {groupedDocs.attachments.length > 0
                  ? <span>{groupedDocs.attachments.length} arquivo(s)</span>
                  : <span className="text-gray-500">nenhum</span>}
              </p>
              {groupedDocs.attachments.length > 0 && (
                <ul className="mt-2 space-y-2">
                  {groupedDocs.attachments.map((a) => {
                    const busy = removingIds.has(String(a.id));
                    return (
                      <li key={a.id} className="flex items-center justify-between rounded-md border px-3 py-2">
                        <p className="truncate text-sm text-gray-700">{a.name}</p>
                        <div className="flex items-center gap-2">
                          <a className="text-[#0D4F97] hover:underline text-sm" href={a.url} target="_blank" rel="noreferrer">Visualizar</a>
                          <Button
                            type="button" variant="outline" size="icon"
                            className="h-8 w-8 text-muted-foreground hover:text-foreground"
                            disabled={busy || loadingDocs || docsLoading}
                            onClick={() => openRemoveModal(a)}
                          >
                            <Trash2 className="h-4 w-4" />
                          </Button>
                        </div>
                      </li>
                    );
                  })}
                </ul>
              )}
            </div>
          </div>
        )}
      </div>

      <ProfessionalDocumentField
        name="volunteerAgreement"
        label="Termo do Voluntário"
        disabled={uploadsDisabled}
      />

      <ProfessionalDocumentField
        name="curriculum"
        label="Currículo"
        disabled={uploadsDisabled}
      />

      <FormField
        control={control}
        name="attachmentAny"
        render={({ field, fieldState }) => {
          const selectedFiles = field.value ?? [];
          return (
            <FormItem>
              <FormLabel className="block text-gray-700">Anexo qualquer</FormLabel>
              <FormControl>
                <Input
                  ref={field.ref}
                  name={field.name}
                  type="file"
                  multiple
                  accept={`${ALLOWED_DOCUMENT_ACCEPT},.docx`}
                  disabled={uploadsDisabled}
                  className="cursor-pointer bg-white"
                  onChange={(event) => {
                    const files = Array.from(event.currentTarget.files ?? []);
                    setValue(field.name, files, { shouldDirty: true, shouldValidate: true });
                    event.currentTarget.value = "";
                  }}
                />
              </FormControl>
              <FormDescription className="text-xs text-gray-500">
                {DOCUMENT_FORMAT_HINT}
              </FormDescription>
              {selectedFiles.length > 0 && (
                <div className="flex items-center justify-between gap-2 rounded border bg-gray-50 p-2 text-sm">
                  {!fieldState.invalid && (
                    <span className="truncate text-xs text-gray-600">
                      Selecionado(s): {selectedFiles.map((file) => file.name).join(", ")}
                    </span>
                  )}
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    disabled={uploadsDisabled}
                    onClick={() => setValue(field.name, [], { shouldDirty: true, shouldValidate: true })}
                  >
                    {fieldState.invalid ? "Limpar seleção" : "Remover"}
                  </Button>
                </div>
              )}
              <FormMessage className="whitespace-pre-line text-red-500" />
            </FormItem>
          );
        }}
      />

      {(errorDocs || successDocs) && (
        <div className="text-sm">
          {errorDocs && <p className="text-red-500">{errorDocs}</p>}
          {successDocs && <p className="text-green-600">Documentos enviados com sucesso!</p>}
        </div>
      )}

      {!!hasAnyUpload && !hasDocumentErrors && (
        <p className="text-xs text-gray-600">Ao salvar, também serão enviados os documentos selecionados.</p>
      )}
    </div>
  );
}
