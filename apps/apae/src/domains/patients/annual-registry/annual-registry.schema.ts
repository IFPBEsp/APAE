import * as z from "zod";

export const annualRegistryFormSchema = z.object({
  year: z.string().min(4, "Ano inválido"),
  bpc: z.enum(["true", "false"]),
    familyIncome: z
    .string()
    .optional()
    .refine((val) => {
      const digits = val?.replace(/\D/g, "") ?? "";
      if (digits === "") return true;
      const num = parseFloat(digits);
      return !isNaN(num) && num >= 20000;
    }, "Mínimo R$ 200,00"),
  diseases: z.string().optional(),
  continuousMedication: z.string().optional().nullable(),
  allergies: z.string().optional(),
  vaccines: z.array(z.any()),
  disorders: z.array(z.any()).min(1, "Selecione ao menos um transtorno"),
  serviceTypes: z.array(z.any()).min(1, "Selecione ao menos um atendimento"),
});

export type AnnualRegistryFormValues = z.infer<typeof annualRegistryFormSchema>;
