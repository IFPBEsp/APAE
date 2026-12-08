import { DocumentUpload } from "@/components/shared/DocumentUpload";
import { Button } from "@/components/ui/button";
import { Checkbox } from "@/components/ui/checkbox";
import {
  FormControl,
  FormField,
  FormItem,
  FormLabel,
} from "@/components/ui/form";
import { cn } from "@/lib/utils";
import React from "react";
import { ControllerProps, FieldPath, FieldValues, useFormContext } from "react-hook-form";

function MembersRegisterForm({
  title,
  buttons,
  children,
  className,
  onSubmit,
}: {
  title: string;
  buttons: React.ReactNode;
} & React.ComponentProps<"form">) {
  return (
    <div className="relative w-full">
      <h2 className="text-xl font-bold text-blue-900/50 mb-4">{title}</h2>
      
      <form
        onSubmit={onSubmit}
        className={cn(
          "flex flex-col w-full", 
          className,
        )}
      >
        <div className="pb-32 space-y-7">
          {children}
        </div>

        <div className="fixed bottom-8 right-12 md:right-24 z-[99] pointer-events-none">          
          <div className="flex gap-4 pointer-events-auto">
            {buttons}
          </div>
          
        </div>
      </form>
    </div>
  );
}

function DoubleColumn({ className, children }: React.ComponentProps<"div">) {
  return (
    <div className={cn("grid grid-cols-1 md:grid-cols-2 gap-6", className)}>
      {children}
    </div>
  );
}

function OptionalDocumentField<
  TFieldValues extends FieldValues,
  TName extends FieldPath<TFieldValues>,
  TTransformedValues,
>({
  name,
  control,
  label,
  onRemove,
  existingDocument,
}: Pick<ControllerProps<TFieldValues, TName, TTransformedValues>, "name" | "control"> & {
  label: string;
  onRemove: () => void;
  existingDocument?: { url: string; name?: string } | null;
}) {
  const { setError, clearErrors } = useFormContext<TFieldValues>();
  const [inputKey, setInputKey] = React.useState(0);

  return (
    <FormField<TFieldValues, TName, TTransformedValues>
      name={name}
      control={control}
      render={({ field, fieldState }) => {
        const value: unknown = field.value;
        const file = value instanceof File ? value : null;

        return (
          <FormItem>
            <FormLabel htmlFor={field.name}>{label}</FormLabel>
            <FormControl>
              <DocumentUpload
                key={inputKey}
                id={field.name}
                file={file}
                externalError={fieldState.error?.message ?? null}
                onFileChange={(selectedFile) => {
                  field.onChange(selectedFile);
                  if (!selectedFile) onRemove();
                }}
                onErrorChange={(error) => {
                  if (error) {
                    setError(field.name, { type: "manual", message: error });
                  } else {
                    clearErrors(field.name);
                  }
                }}
              />
            </FormControl>
            {existingDocument?.url && (
              <div className="flex items-center justify-between gap-2 text-sm bg-gray-50 p-2 rounded border">
                <span
                  className="text-xs text-gray-600 truncate"
                  title={existingDocument.name}
                >
                  {file
                    ? "Arquivo atual será substituído ao salvar"
                    : "Arquivo atual anexado"}
                </span>
                <a
                  href={existingDocument.url}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="text-xs font-medium text-[#0D4F97] hover:underline shrink-0"
                >
                  Visualizar
                </a>
              </div>
            )}
            {fieldState.error?.type === "manual" && !file && (
              <Button
                type="button"
                variant="outline"
                size="sm"
                className="justify-self-start"
                onClick={() => {
                  clearErrors(field.name);
                  setInputKey((key) => key + 1);
                }}
              >
                Limpar seleção
              </Button>
            )}
          </FormItem>
        );
      }}
    />
  );
}

function DoubleCheckboxFormField<
  TFieldValues extends FieldValues = FieldValues,
  TName extends FieldPath<TFieldValues> = FieldPath<TFieldValues>,
>({
  labels,
  ...props
}: Omit<ControllerProps<TFieldValues, TName>, "render"> & {
  labels: {
    main: string;
    true: string;
    false: string;
  };
}) {
  return (
    <FormField
      render={() => (
        <FormItem className="flex flex-row items-center">
          <FormLabel>{labels.main}</FormLabel>
          <FormField
            render={({ field }) => {
              return (
                <FormItem className="flex flex-row items-center">
                  <FormControl>
                    <Checkbox
                      checked={field.value}
                      onCheckedChange={() => field.onChange(true)}
                    />
                  </FormControl>
                  <FormLabel>{labels.true}</FormLabel>
                </FormItem>
              );
            }}
            {...props}
          />
          <FormField
            render={({ field }) => {
              return (
                <FormItem className="flex flex-row items-center">
                  <FormControl>
                    <Checkbox
                      checked={!field.value}
                      onCheckedChange={() => field.onChange(false)}
                    />
                  </FormControl>
                  <FormLabel>{labels.false}</FormLabel>
                </FormItem>
              );
            }}
            {...props}
          />
        </FormItem>
      )}
      {...props}
    />
  );
}

function FormButton({
  className,
  children,
  ...props
}: React.ComponentProps<"button">) {
  return (
    <Button
      className={cn(
        "bg-yellow-300 text-blue-900 px-8 py-6 text-lg cursor-pointer hover:bg-blue-900 hover:text-white",
        className,
      )}
      size="lg"
      {...props}
    >
      {children}
    </Button>
  );
}

export {
  MembersRegisterForm,
  DoubleColumn,
  DoubleCheckboxFormField,
  OptionalDocumentField,
  FormButton,
};
