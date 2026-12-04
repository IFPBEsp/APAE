import z from "zod";
import { parseCivilDate } from "@/lib/date";
import { optionalPhotoSchema } from "@/lib/photo.schema";
import {
  cpfSchema,
  nomeCompletoSchema,
  rgSchema,
  telefoneSchema,
} from "@/lib/personal-data.schema";
import { addressSchema } from "@/schemas/shared/address.schema";
import {
  documentFileSchema,
  optionalDocumentFileSchema,
} from "@/schemas/shared/document.schema";

const OptionalRG = z
  .string()
  .refine(
    (value) => value === "" || rgSchema.safeParse(value).success,
    "Formato de RG inválido",
  );

const CNS = z
  .string()
  .min(1, "CNS é obrigatório")
  .min(18, "CNS deve ter pelo menos 18 dígitos")
  .regex(/^\d{3} \d{4} \d{4} \d{4}$/, "Formato de CNS inválido");

const NIS = z
  .string()
  .length(11, "O NIS deve ter exatamente 11 dígitos")
  .regex(/^\d+$/, "O NIS deve conter apenas números")
  .optional()
  .or(z.literal(""));

const BIRTH_CERTIFICATE_MAX_DIGITS = 32;
const BIRTH_CERTIFICATE_REQUIRED_MESSAGE =
  "Informe o número da certidão de nascimento";

const BIRTH_DATE_REQUIRED_MESSAGE = "Data de nascimento é obrigatória";

const countDigits = (value: string) => value.replace(/\D/g, "").length;

export const birthCertificateSchema = z
  .string({ error: BIRTH_CERTIFICATE_REQUIRED_MESSAGE })
  .refine((value) => countDigits(value) >= 1, {
    message: BIRTH_CERTIFICATE_REQUIRED_MESSAGE,
  })
  .refine((value) => countDigits(value) <= BIRTH_CERTIFICATE_MAX_DIGITS, {
    message: "Número da certidão de nascimento inválido",
  });

const civilDateSchema = (
  futureMessage: string,
  minYearsBack: number,
  minMessage: string,
  requiredMessage: string,
) =>
  z.preprocess(
    (value) => parseCivilDate(value as string | Date | null | undefined),
    z
      .date({
        error: (issue) =>
          issue.input === null || issue.input === undefined
            ? requiredMessage
            : "Data inválida",
      })
      .refine((date) => date <= new Date(), { message: futureMessage })
      .refine(
        (date) => {
          const minDate = new Date();
          minDate.setFullYear(minDate.getFullYear() - minYearsBack);
          return date >= minDate;
        },
        { message: minMessage },
      ),
  ) as unknown as z.ZodType<Date, string | Date | null | undefined>;

const optionalCivilDateSchema = z
  .union([z.string(), z.date(), z.null(), z.undefined()])
  .transform((value): Date | null => {
    if (value === "" || value === null || value === undefined) {
      return null;
    }

    return parseCivilDate(value as string | Date) ?? null;
  })
  .refine((date) => date === null || date <= new Date(), {
    message: "Data de emissão não pode ser futura",
  })
  .refine(
    (date) => {
      if (date === null) return true;

      const minDate = new Date();
      minDate.setFullYear(minDate.getFullYear() - 50);
      return date >= minDate;
    },
    { message: "Data de emissão muito antiga" },
  );

export const Personal = z
  .object({
    name: nomeCompletoSchema,
    cpf: cpfSchema,
    cpfFile: optionalDocumentFileSchema,
    phone: z
      .string()
      .optional()
      .refine(
        (value) => !value || telefoneSchema.safeParse(value).success,
        "Número de telefone inválido",
      ),
    rg: z.object({
      number: OptionalRG,
      issuing: z.object({
        body: z
          .string()
          .max(13, "Órgão emissor muito longo")
          .refine(
            (value) => value === "" || /^[A-Z]{2,10}\/[A-Z]{2}$/.test(value),
            "Formato inválido. Use SSP/UF, DETRAN/RJ, etc.",
          ),
        date: optionalCivilDateSchema,
      }),
      file: optionalDocumentFileSchema,
    }),
    cns: CNS,
    nis: NIS,
    birth: z
      .object({
        certificate: birthCertificateSchema,
        file: optionalDocumentFileSchema,
        registryOffice: z.string().optional(),
        book: z.string().optional(),
        fls: z.string().optional(),
        date: civilDateSchema(
          "Data de nascimento não pode ser futura",
          150,
          "Data de nascimento inválida",
          BIRTH_DATE_REQUIRED_MESSAGE,
        ).refine(
          (date) => {
            const today = new Date();
            const age = today.getFullYear() - date.getFullYear();
            return age >= 0;
          },
          {
            message: "Idade deve ser positiva",
          },
        ),
        place: z.string().min(1, "Naturalidade é obrigatória."),
      })
      .superRefine((birth, ctx) => {
        const digits = countDigits(birth.certificate);
        if (digits < 1 || digits >= BIRTH_CERTIFICATE_MAX_DIGITS) return;

        const required = [
          ["registryOffice", "Cartório é obrigatório"],
          ["book", "Livro é obrigatório"],
          ["fls", "Folha é obrigatória"],
        ] as const;

        for (const [field, message] of required) {
          if (!birth[field]?.trim()) {
            ctx.addIssue({ code: "custom", message, path: [field] });
          }
        }
      }),
  })
  .superRefine((data, ctx) => {
    if (!data.rg.number.trim()) return;

    if (data.rg.issuing.body === "") {
      ctx.addIssue({
        code: "custom",
        message: "Órgão emissor é obrigatório",
        path: ["rg", "issuing", "body"],
      });
    }

    if (!data.rg.issuing.date) {
      ctx.addIssue({
        code: "custom",
        message: "Data de emissão é obrigatória",
        path: ["rg", "issuing", "date"],
      });
      return;
    }
    if (!data.birth.date) return;

    if (data.rg.issuing.date <= data.birth.date) {
      ctx.addIssue({
        code: "custom",
        message: "A data de emissão do RG não pode ser anterior ao nascimento",
        path: ["rg", "issuing", "date"],
      });
    }
  });

export const Address = addressSchema.extend({
  proofOfAddress: optionalDocumentFileSchema,
});

export const Additionals = z.object({
  diseases: z.string().optional(),
  medications: z.string().optional().nullable(),
  vaccines: z.array(z.string().min(1)),
  allergies: z.string().optional(),
  disability: z.object({
    types: z
      .array(z.string().min(1))
      .min(1, "Selecione pelo menos uma opção."),
    report: documentFileSchema,
  }),
  care: z.object({
    types: z
      .array(z.string().min(1))
      .min(1, "O tipo de atendimento é obrigatório."),
  }),
  bpc: z.boolean(),
  householdIncome: z
    .string()
    .optional()
    .refine((val) => {
      const digits = val?.replace(/\D/g, "") ?? "";
      if (digits === "") return true;
      const num = parseFloat(digits);
      return !isNaN(num) && num >= 20000;
    }, "A renda familiar deve ser pelo menos R$ 200,00"),
});

export const Kinship = z.object({
  rg: OptionalRG,
  cpf: cpfSchema.or(z.literal("")),
  alive: z.boolean(),
  name: nomeCompletoSchema,
  occupation: z
    .string()
    .optional()
    .refine(
      (value) => !value || value.trim() === "" || value.trim().length >= 2,
      "Profissão inválida",
    ),
  type: z.string().min(1, "Informar o parentesco é obrigatório."),
  isLegalGuardian: z.boolean().default(false).optional(),
});

export const Kinships = z.object({
  kinships: z.array(Kinship).min(1, "Cadastre pelo menos um parente."),
});

export const Guardian = z.object({
  name: nomeCompletoSchema,
  contact: z
    .string()
    .optional()
    .refine(
      (value) => !value?.trim() || telefoneSchema.safeParse(value).success,
      "Número de telefone inválido",
    ),

  kinship: z.string().min(1, "Informar o parentesco é obrigatório."),
  address: addressSchema,
  residesWithPatient: z.boolean().optional(),
});

export const ROLE_REQUIRED_MESSAGE =
  "Selecione pelo menos uma função: Paciente ou Aluno.";

const hasAtLeastOneRole = (value: { isPatient: boolean; isStudent: boolean }) =>
  value.isPatient || value.isStudent;

export const ProfileBase = z.object({
  isPatient: z.boolean(),
  isStudent: z.boolean(),
  photo: optionalPhotoSchema,
});

export const withRoleRefinement = <
  T extends z.ZodType<{ isPatient: boolean; isStudent: boolean }>,
>(
  schema: T,
) =>
  schema.refine(hasAtLeastOneRole, {
    message: ROLE_REQUIRED_MESSAGE,
    path: ["isPatient"],
  });

export const Profile = withRoleRefinement(ProfileBase);

export type PersonalData = z.infer<typeof Personal>;
export type AddressData = z.infer<typeof Address>;
export type AdditionalsData = z.infer<typeof Additionals>;
export type KinshipData = z.infer<typeof Kinship>;
export type GuardianData = z.infer<typeof Guardian>;
export type ProfileData = z.infer<typeof Profile>;
export type KinshipsData = z.infer<typeof Kinships>;
