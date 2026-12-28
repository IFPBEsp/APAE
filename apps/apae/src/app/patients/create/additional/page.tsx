"use client";

import {
  Form,
  FormControl,
  FormField,
  FormItem,
  FormLabel,
  FormMessage,
} from "@/components/ui/form";
import { Input } from "@/components/ui/input";
import {
  MembersRegisterStep,
  useMembersRegisterContext,
} from "@/domains/patients/hooks/use-members-register-context";
import { Additionals, AdditionalsData } from "@/domains/patients/schemas/member-schemas";
import { EditAdditionals } from "@/domains/patients/schemas/edit-member-schemas";
import { zodResolver } from "@hookform/resolvers/zod";
import React, { useState, useEffect } from "react";
import { useForm } from "react-hook-form";
import { handleBackendValidationErrors } from "@/lib/utils/form-errors";
import { usePathname } from "next/navigation";

import z from "zod";
import {
  DoubleCheckboxFormField,
  DoubleColumn,
  FormButton,
  MembersRegisterForm,
} from "@/domains/patients/components/form";
import { DocumentUpload } from "@/components/shared/DocumentUpload";
import { CreatableMultiSelect } from "@/components/creatable-multi-select";
import { useVaccinesContext } from "@/domains/vaccines/use-vaccines";
import {
  Dialog,
  DialogContent,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Button } from "@/components/ui/button";
import { useDisordersContext } from "@/domains/disorders/use-disorders";
import { formatOptionalCurrency, capitalizeFirst } from "@/lib/formats";
import { useFetchServiceTypes } from "@/domains/service-types";
import { CreateCare } from "@/domains/patients/schemas/care-schemas";

import { CreateVaccineDialog } from "@/domains/patients/components/dialogs/CreateVaccineDialog";
import { CreateCareDialog } from "@/domains/patients/components/dialogs/CreateCareDialog";
import { CreateDisorderDialog } from "@/domains/patients/components/dialogs/CreateDisorderDialog";

export default function MembersRegisterAdditionalsPage() {
  const [modal, setModal] = useState<"disorder" | "vaccine" | "care" | null>(
    null,
  );
  const [refreshKey, setRefreshKey] = useState(0);

  const { serviceTypes, refetch } = useFetchServiceTypes();
  const { vaccines } = useVaccinesContext();
  const { disorders } = useDisordersContext();

  const {
    state: { additionals },
    setters: { setAdditionalsData, setStep },
  } = useMembersRegisterContext();

  const [isLoading, setIsLoading] = useState(false);

  const pathname = usePathname();
  const isEditing = pathname.includes("/edit");
  const currentSchema = isEditing ? EditAdditionals : Additionals;

  const form = useForm<z.infer<typeof Additionals>>({
    mode: "onBlur",
    resolver: zodResolver(currentSchema as typeof Additionals),
    defaultValues: additionals as AdditionalsData,
  });

  useEffect(() => {
    if (isEditing) return;

    const hasData =
      Boolean(additionals.diseases) ||
      additionals.vaccines.length > 0 ||
      additionals.disability.report instanceof File;

    if (hasData) {
      form.reset(additionals as AdditionalsData);
    }
  }, [additionals, form, isEditing]);

  const onSubmit = async (values: z.infer<typeof Additionals>) => {
    if (isEditing) {
      setStep(MembersRegisterStep.PROFILE);
      return;
    }

    setIsLoading(true);
    try {
      setAdditionalsData({
        ...values,
        vaccines: values.vaccines ?? [],
      });
      setStep(MembersRegisterStep.PROFILE);
    } catch (error: unknown) {
      const err = error as { response?: { data?: Record<string, string[]> } };
      if (err.response?.data) {
        handleBackendValidationErrors(err.response.data, form.setError);
      };
    } finally {
      setIsLoading(false);
    }
  };

  return (
    <>
      {!isEditing && (
        <>
          <CreateCareDialog
            open={modal === "care"}
            onConfirm={refetch}
            onOpenChange={(value: boolean) => setModal(value ? "care" : null)}
            onSuccess={(newName: string) => {
              const currentValues = form.getValues("care.types") || [];
              if (!currentValues.includes(newName)) {
                form.setValue("care.types", [...currentValues, newName], {
                  shouldDirty: true,
                  shouldValidate: true,
                });
                setRefreshKey((k) => k + 1);
              }
            }}
          />
          <CreateDisorderDialog
            open={modal === "disorder"}
            onOpenChange={(value: boolean) => setModal(value ? "disorder" : null)}
            onSuccess={(newName: string) => {
              const currentValues = form.getValues("disability.types") || [];
              if (!currentValues.includes(newName)) {
                form.setValue("disability.types", [...currentValues, newName], {
                  shouldDirty: true,
                  shouldValidate: true,
                });
                setRefreshKey((k) => k + 1);
              }
            }}
          />
          <CreateVaccineDialog
            open={modal === "vaccine"}
            onOpenChange={(value: boolean) => setModal(value ? "vaccine" : null)}
            onSuccess={(newName: string) => {
              const currentValues = form.getValues("vaccines") || [];
              if (!currentValues.includes(newName)) {
                form.setValue("vaccines", [...currentValues, newName], {
                  shouldDirty: true,
                  shouldValidate: true,
                });
                setRefreshKey((k) => k + 1);
              }
            }}
          />
        </>
      )}

      <Form {...form}>
        <MembersRegisterForm
          title={
            isEditing
              ? "Editar Informações Adicionais"
              : "Informações Adicionais"
          }
          onSubmit={form.handleSubmit(onSubmit)}
          buttons={
            <>
              <FormButton
                type="button"
                onClick={() => setStep(MembersRegisterStep.ADDRESS)}
                disabled={isLoading}
              >
                Voltar
              </FormButton>

              <FormButton type="submit" disabled={isLoading}>
                {isLoading ? "Validando..." : "Próximo"}
              </FormButton>
            </>
          }
        >
          <DoubleColumn>
            {isEditing && (
              <p className="text-sm text-gray-600 md:col-span-2">
                As informações de Saúde &amp; Social são gerenciadas por ano no Registro Anual, na página de detalhes do paciente.
              </p>
            )}

            {!isEditing && (
              <FormField
                control={form.control}
                name="diseases"
                render={({ field }) => (
                  <FormItem>
                    <FormLabel>Doenças (atuais e anteriores)</FormLabel>
                    <FormControl>
                      <Input
                        placeholder="Ex.: Diabetes, Hipertensão, Catapora"
                        {...field}
                        value={field.value ?? ""}
                        onChange={(e) => field.onChange(capitalizeFirst(e.target.value))}
                      />
                    </FormControl>
                    <FormMessage />
                  </FormItem>
                )}
              />
            )}

            {!isEditing && (
              <FormField
                control={form.control}
                name="vaccines"
                render={({ field }) => (
                  <FormItem>
                    <FormLabel>Vacinas Tomadas</FormLabel>
                    <FormControl>
                      <CreatableMultiSelect
                        key={`vaccines-select-${refreshKey}`}
                        defaultValue={field.value || []}
                        value={field.value || []}
                        options={[
                          ...vaccines.map((vac) => ({
                            label: vac.name,
                            value: vac.name,
                          })),
                          ...(field.value || [])
                            .filter(
                              (val: string) =>
                                !vaccines.some((v) => v.name === val),
                            )
                            .map((val: string) => ({ label: val, value: val })),
                        ]}
                        onValueChange={field.onChange}
                        placeholder="Selecione as vacinas"
                        hideSelectAll={true}
                        onCreate={() => setModal("vaccine")}
                      />
                    </FormControl>
                    <FormMessage />
                  </FormItem>
                )}
              />
            )}

            {!isEditing && (
              <FormField
                control={form.control}
                name="medications"
                render={({ field }) => (
                  <FormItem>
                    <FormLabel>Medicação</FormLabel>
                    <FormControl>
                      <Input
                        placeholder="Losartana, paracetamol"
                        {...field}
                        value={field.value ?? ""}
                        onChange={(e) => field.onChange(capitalizeFirst(e.target.value))}
                      />
                    </FormControl>
                    <FormMessage />
                  </FormItem>
                )}
              />
            )}

            {!isEditing && (
              <FormField
                control={form.control}
                name="allergies"
                render={({ field }) => (
                  <FormItem>
                    <FormLabel>Tem alergias? Quais?</FormLabel>
                    <FormControl>
                      <Input
                        placeholder="Alergia a abacaxi"
                        {...field}
                        onChange={(e) => field.onChange(capitalizeFirst(e.target.value))}
                      />
                    </FormControl>
                    <FormMessage />
                  </FormItem>
                )}
              />
            )}

            {!isEditing && (
              <>
                <FormField
                  control={form.control}
                  name="disability.types"
                  render={({ field }) => (
                    <FormItem>
                      <FormLabel>Tipos de Deficiências *</FormLabel>
                      <FormControl>
                        <CreatableMultiSelect
                          key={`disorders-select-${refreshKey}`}
                          defaultValue={field.value || []}
                          value={field.value || []}
                          options={[
                            ...disorders.map((dis) => ({
                              label: dis.name,
                              value: dis.name,
                            })),
                            ...(field.value || [])
                              .filter(
                                (val: string) =>
                                  !disorders.some((d) => d.name === val),
                              )
                              .map((val: string) => ({ label: val, value: val })),
                          ]}
                          onValueChange={field.onChange}
                          onCreate={() => setModal("disorder")}
                          placeholder="Selecione as deficiências"
                          hideSelectAll={true}
                        />
                      </FormControl>
                      <FormMessage />
                    </FormItem>
                  )}
                />

                <FormField
                  control={form.control}
                  name="disability.report"
                  render={({ field, fieldState }) => (
                    <FormItem>
                      <FormLabel>Laudo *</FormLabel>
                      <FormControl>
                        <DocumentUpload
                          id={field.name}
                          inputTestId="patient-additional-report-input"
                          file={field.value instanceof File ? field.value : null}
                          externalError={fieldState.error?.message ?? null}
                          onFileChange={(file) => {
                            field.onChange(file ?? undefined);
                          }}
                          onErrorChange={(err) => {
                            if (err) {
                              form.setError("disability.report", {
                                type: "manual",
                                message: err,
                              });
                            } else {
                              form.clearErrors("disability.report");
                            }
                          }}
                        />
                      </FormControl>
                    </FormItem>
                  )}
                />

                <FormField
                  control={form.control}
                  name="care.types"
                  render={({ field }) => (
                    <FormItem>
                      <FormLabel>Tipo de Atendimento *</FormLabel>
                      <FormControl>
                        <CreatableMultiSelect
                          key={`cares-select-${refreshKey}`}
                          defaultValue={field.value || []}
                          value={field.value || []}
                          options={[
                            ...serviceTypes.map((care: { area: string }) => ({
                              label: care.area,
                              value: care.area,
                            })),
                            ...(field.value || [])
                              .filter(
                                (val: string) =>
                                  !serviceTypes.some(
                                    (c: { area: string }) => c.area === val,
                                  ),
                              )
                              .map((val: string) => ({ label: val, value: val })),
                          ]}
                          onValueChange={field.onChange}
                          placeholder="Selecione os atendimentos necessários"
                          hideSelectAll={true}
                          onCreate={() => setModal("care")}
                        />
                      </FormControl>
                      <FormMessage />
                    </FormItem>
                  )}
                />

                <FormField
                  control={form.control}
                  name="householdIncome"
                  render={({ field }) => (
                    <FormItem>
                      <FormLabel>Renda Familiar:</FormLabel>
                      <FormControl>
                        <Input
                          placeholder="R$ 2.100,00"
                          maxLength={15}
                          value={field.value ?? ""}
                          onChange={(e) =>
                            field.onChange(formatOptionalCurrency(e.target.value))
                          }
                        />
                      </FormControl>
                      <FormMessage />
                    </FormItem>
                  )}
                />

                <DoubleCheckboxFormField
                  control={form.control}
                  name="bpc"
                  labels={{
                    main: "Possui BPC? *",
                    true: "Sim",
                    false: "Não",
                  }}
                />
              </>
            )}
          </DoubleColumn>
        </MembersRegisterForm>
      </Form>
    </>
  );
}
