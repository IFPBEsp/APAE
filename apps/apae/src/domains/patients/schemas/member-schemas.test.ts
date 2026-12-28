import { describe, expect, it } from "vitest";
import {
  Address,
  Additionals,
  Personal,
  Guardian,
  Kinship,
  birthCertificateSchema,
} from "./member-schemas";
import { EditAdditionals } from "./edit-member-schemas";
import { annualRegistryFormSchema } from "@/domains/patients/annual-registry/annual-registry.schema";
import { mapRegistryToFormValues } from "@/domains/patients/annual-registry/use-annual-registry-modal";
import { MAX_FILE_SIZE_BYTES } from "@/lib/constants";

const MATRICULA = "12345678901234567890123456789012";
const MATRICULA_FORMATADA = "123456 78 90 1234 5 67890 123 4567890 12";
const MENSAGEM_OBRIGATORIA = "Informe o número da certidão de nascimento";

function firstError(value: string) {
  const result = birthCertificateSchema.safeParse(value);
  return result.success ? null : result.error.issues[0].message;
}

describe.each([
  ["birth.file", Personal.shape.birth.shape.file],
  ["rg.file", Personal.shape.rg.shape.file],
  ["cpfFile", Personal.shape.cpfFile],
  ["proofOfAddress", Address.shape.proofOfAddress],
] as const)("Documento opcional %s", (_name, schema) => {
  it("aceita quando não há arquivo", () => {
    expect(schema.safeParse(undefined).success).toBe(true);
  });

  it.each([
    ["documento.pdf", "application/pdf"],
    [
      "documento.docx",
      "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    ],
  ])("aceita %s", (name, type) => {
    const file = new File(["documento"], name, { type });

    expect(schema.safeParse(file).success).toBe(true);
  });

  it("rejeita TXT com a mensagem de formato inválido", () => {
    const file = new File(["documento"], "documento.txt", { type: "text/plain" });
    const result = schema.safeParse(file);

    expect(result.error?.issues[0]?.message).toBe(
      "Formato inválido. Use PDF, DOCX, PNG, JPG ou WEBP",
    );
  });

  it("rejeita PDF acima de 10MB com a mensagem de limite", () => {
    const file = new File(
      [new Uint8Array(MAX_FILE_SIZE_BYTES + 1)],
      "documento.pdf",
      { type: "application/pdf" },
    );
    const result = schema.safeParse(file);

    expect(result.error?.issues[0]?.message).toBe(
      "O arquivo excede o limite máximo permitido de 10MB",
    );
  });
});

describe("birthCertificateSchema (#1122)", () => {
  it("aceita matrícula de 32 dígitos com máscara", () => {
    expect(birthCertificateSchema.safeParse(MATRICULA_FORMATADA).success).toBe(
      true,
    );
  });

  it("aceita matrícula de 32 dígitos sem máscara", () => {
    expect(birthCertificateSchema.safeParse(MATRICULA).success).toBe(true);
  });

  it("aceita certidão antiga com menos de 32 dígitos", () => {
    expect(birthCertificateSchema.safeParse("12345").success).toBe(true);
    expect(birthCertificateSchema.safeParse("1").success).toBe(true);
  });

  it("recusa campo vazio", () => {
    expect(firstError("")).toBe(MENSAGEM_OBRIGATORIA);
  });

  it("recusa texto sem nenhum dígito", () => {
    expect(firstError("   ")).toBe(MENSAGEM_OBRIGATORIA);
    expect(firstError("abc")).toBe(MENSAGEM_OBRIGATORIA);
  });

  it("recusa mais de 32 dígitos", () => {
    expect(birthCertificateSchema.safeParse(`${MATRICULA}1`).success).toBe(
      false,
    );
  });

  it("não cita 32 dígitos nas mensagens de erro", () => {
    expect(firstError("")).not.toMatch(/32/);
    expect(firstError(`${MATRICULA}1`)).not.toMatch(/32/);
  });
});

describe("Órgão emissor", () => {
  const validPersonalBase = {
    name: "João da Silva",
    cpf: "529.982.247-25",
    phone: "(83) 99999-9999",
    rg: {
      number: "1234567",
      issuing: {
        body: "SSP/PB",
        date: new Date(2020, 0, 1),
      },
    },
    cns: "123 4567 8901 2345",
    birth: {
      certificate: "123456 01 55 2010 1 12345 123 1234567 12",
      date: new Date(2010, 0, 1),
      place: "Campina Grande",
    },
  };

  const withIssuingBody = (body: string) =>
    Personal.safeParse({
      ...validPersonalBase,
      rg: {
        ...validPersonalBase.rg,
        issuing: { ...validPersonalBase.rg.issuing, body },
      },
    });

  it("aceita os dados pessoais sem a cópia opcional da certidão", () => {
    expect(Personal.safeParse(validPersonalBase).success).toBe(true);
  });

  it("aceita a cópia opcional da certidão como arquivo", () => {
    expect(
      Personal.safeParse({
        ...validPersonalBase,
        birth: {
          ...validPersonalBase.birth,
          file: new File(["cópia"], "certidao.pdf", {
            type: "application/pdf",
          }),
        },
      }).success,
    ).toBe(true);
  });

  it("aceita a cópia opcional do CPF como arquivo", () => {
    expect(
      Personal.safeParse({
        ...validPersonalBase,
        cpfFile: new File(["cópia"], "cpf.pdf", {
          type: "application/pdf",
        }),
      }).success,
    ).toBe(true);
  });

  it.each(["SSP/PB", "PC/RJ", "DETRAN/RJ", "MARINHA/RJ"])(
    "aceita órgão emissor válido: %s",
    (body) => {
      expect(withIssuingBody(body).success).toBe(true);
    },
  );

  it.each(["D/SP", "DETRAN/RJX", "DETRAN-RJ", "DETRAN/R", "DETRANRJ"])(
    "recusa órgão emissor inválido: %s",
    (body) => {
      expect(withIssuingBody(body).success).toBe(false);
    },
  );

  it("aceita órgão emissor com 13 caracteres", () => {
    expect(withIssuingBody("ABCDEFGHIJ/RJ").success).toBe(true);
  });

  it("recusa órgão emissor com mais de 13 caracteres", () => {
    expect(withIssuingBody("ABCDEFGHIJK/RJ").success).toBe(false);
  });
});

describe("CPF do parente", () => {
  const parent = {
    rg: "",
    cpf: "",
    alive: true,
    name: "João da Silva",
    occupation: "Professor",
    type: "Pai",
  };

  it("aceita CPF vazio", () => {
    expect(Kinship.safeParse(parent).success).toBe(true);
  });

  it("continua recusando CPF preenchido inválido", () => {
    expect(
      Kinship.safeParse({ ...parent, cpf: "123.456.789-00" }).success,
    ).toBe(false);
  });

  it("aceita CPF preenchido válido", () => {
    expect(
      Kinship.safeParse({ ...parent, cpf: "529.982.247-25" }).success,
    ).toBe(true);
  });
});

describe("Nomes com símbolos nos membros", () => {
  const nomes = [
    "Ana Clara D'Ávila",
    "Maria Sant’Ana",
    "Ana-Clara Souza",
    "José Silva Jr.",
  ];

  const validAddress = {
    cep: "58135-000",
    state: "PB",
    city: "Esperança",
    neighborhood: "Centro",
    street: "Rua A",
    number: "100",
    complement: "Casa",
  };

  it.each(nomes)("aceita nome no responsável: %s", (name) => {
    const result = Guardian.safeParse({
      name,
      contact: "(83) 99999-9999",
      kinship: "Mãe",
      address: validAddress,
    });

    expect(result.success).toBe(true);
  });

  it.each(nomes)("aceita nome no parente: %s", (name) => {
    const result = Kinship.safeParse({
      rg: "",
      cpf: "529.982.247-25",
      alive: true,
      name,
      occupation: "Professora",
      type: "Mãe",
    });

    expect(result.success).toBe(true);
  });
});

describe("Cartório, livro e folha (#1132)", () => {
  const CERTIDAO_ANTIGA = "12345";
  const base = {
    name: "João da Silva",
    cpf: "529.982.247-25",
    phone: "(83) 99999-9999",
    rg: { number: "", issuing: { body: "", date: null } },
    cns: "123 4567 8901 2345",
    birth: {
      certificate: CERTIDAO_ANTIGA,
      date: new Date(2010, 0, 1),
      place: "Campina Grande",
    },
  };

  const parse = (birth: Record<string, unknown>) =>
    Personal.safeParse({ ...base, birth: { ...base.birth, ...birth } });

  const errorPaths = (birth: Record<string, unknown>) => {
    const result = parse(birth);
    return result.success
      ? []
      : result.error.issues.map((i) => i.path.join("."));
  };

  it("exige os três campos com certidão de menos de 32 dígitos", () => {
    expect(errorPaths({})).toEqual(
      expect.arrayContaining([
        "birth.registryOffice",
        "birth.book",
        "birth.fls",
      ]),
    );
  });

  it("retorna erro apenas nos campos faltantes", () => {
    const paths = errorPaths({ registryOffice: "Cartório X", book: "  " });
    expect(paths).toContain("birth.book");
    expect(paths).toContain("birth.fls");
    expect(paths).not.toContain("birth.registryOffice");
  });

  it("aceita certidão curta com os três campos preenchidos", () => {
    expect(
      parse({ registryOffice: "Cartório X", book: "A", fls: "10" }).success,
    ).toBe(true);
  });

  it("exige os campos com 31 dígitos", () => {
    expect(errorPaths({ certificate: "1".repeat(31) })).toContain(
      "birth.fls",
    );
  });

  it("não valida os campos com 32 dígitos sem máscara", () => {
    expect(parse({ certificate: "1".repeat(32) }).success).toBe(true);
  });

  it("não valida os campos com 32 dígitos com máscara", () => {
    expect(
      parse({ certificate: "123456 78 90 1234 5 67890 123 4567890 12" })
        .success,
    ).toBe(true);
  });
});

describe("Laudo da deficiência no cadastro de paciente (#1084)", () => {
  const makeFile = (name: string, type: string, size = 1024) =>
    new File([new Uint8Array(size)], name, { type });

  const baseAdditionals = {
    diseases: "Nenhuma",
    medications: "Nenhum",
    vaccines: ["BCG"],
    allergies: "Nenhuma",
    disability: {
      types: ["TEA"],
      report: makeFile("laudo.pdf", "application/pdf"),
    },
    care: {
      types: ["Psicologia"],
    },
    bpc: false,
    householdIncome: "R$ 1.500,00",
  };

  it("aceita laudo em PDF e em DOCX válidos", () => {
    expect(Additionals.safeParse(baseAdditionals).success).toBe(true);

    const docxReport = makeFile(
      "laudo.docx",
      "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    );
    expect(
      Additionals.safeParse({
        ...baseAdditionals,
        disability: { ...baseAdditionals.disability, report: docxReport },
      }).success,
    ).toBe(true);
  });

  it("rejeita laudo vazio, em formato inválido ou acima de 10MB", () => {
    const emptyReport = makeFile("vazio.pdf", "application/pdf", 0);
    const txtReport = makeFile("laudo.txt", "text/plain");
    const bigReport = makeFile(
      "grande.pdf",
      "application/pdf",
      MAX_FILE_SIZE_BYTES + 1,
    );

    const emptyResult = Additionals.safeParse({
      ...baseAdditionals,
      disability: { ...baseAdditionals.disability, report: emptyReport },
    });
    const txtResult = Additionals.safeParse({
      ...baseAdditionals,
      disability: { ...baseAdditionals.disability, report: txtReport },
    });
    const bigResult = Additionals.safeParse({
      ...baseAdditionals,
      disability: { ...baseAdditionals.disability, report: bigReport },
    });

    expect(emptyResult.success).toBe(false);
    expect(txtResult.success).toBe(false);
    expect(bigResult.success).toBe(false);

    if (!txtResult.success) {
      expect(txtResult.error.issues[0].message).toBe(
        "Formato inválido. Use PDF, DOCX, PNG, JPG ou WEBP",
      );
    }
    if (!bigResult.success) {
      expect(bigResult.error.issues[0].message).toBe(
        "O arquivo excede o limite máximo permitido de 10MB",
      );
    }
  });
});

describe("Campo Doenças opcional (#1151)", () => {
  const validAdditionalsBase = {
    medications: "Losartana",
    vaccines: ["BCG"],
    allergies: "Poeira",
    disability: {
      types: ["TEA"],
      report: new File([new Uint8Array(10)], "laudo.pdf", { type: "application/pdf" }),
    },
    care: {
      types: ["Psicologia"],
    },
    bpc: false,
    householdIncome: "R$ 1.500,00",
  };

  it("Additionals aceita doenças vazio, omitido ou preenchido", () => {
    expect(Additionals.safeParse({ ...validAdditionalsBase, diseases: "" }).success).toBe(true);
    expect(Additionals.safeParse({ ...validAdditionalsBase }).success).toBe(true);
    expect(
      Additionals.safeParse({ ...validAdditionalsBase, diseases: "Diabetes, Catapora" }).success,
    ).toBe(true);
  });

  const validAnnualRegistryBase = {
    year: "2026",
    bpc: "false" as const,
    familyIncome: "R$ 1.500,00",
    continuousMedication: "Losartana",
    allergies: "Poeira",
    vaccines: [{ name: "BCG" }],
    disorders: [{ name: "TEA" }],
    serviceTypes: [{ area: "Psicologia" }],
  };

  it("annualRegistryFormSchema aceita doenças vazio, omitido ou preenchido", () => {
    expect(
      annualRegistryFormSchema.safeParse({ ...validAnnualRegistryBase, diseases: "" }).success,
    ).toBe(true);
    expect(annualRegistryFormSchema.safeParse({ ...validAnnualRegistryBase }).success).toBe(true);
    expect(
      annualRegistryFormSchema.safeParse({
        ...validAnnualRegistryBase,
        diseases: "Hipertensão, Catapora",
      }).success,
    ).toBe(true);
  });

  it("mapRegistryToFormValues abre o campo vazio quando diseases é null, vazio ou 'Não informado'", () => {
    const baseRegistry = {
      bpc: false,
      familyIncome: 1500,
      continuousMedication: "Losartana",
    };

    expect(
      mapRegistryToFormValues("2026", { ...baseRegistry, diseases: null }).diseases,
    ).toBe("");
    expect(
      mapRegistryToFormValues("2026", { ...baseRegistry, diseases: "   " }).diseases,
    ).toBe("");
    expect(
      mapRegistryToFormValues("2026", { ...baseRegistry, diseases: "Não informado" })
        .diseases,
    ).toBe("");
    expect(
      mapRegistryToFormValues("2026", { ...baseRegistry, diseases: "Diabetes" }).diseases,
    ).toBe("Diabetes");
  });
});

describe("Campo Vacinas tomadas opcional (#1154)", () => {
  const validAdditionalsBase = {
    diseases: "",
    medications: "Losartana",
    allergies: "Poeira",
    disability: {
      types: ["TEA"],
      report: new File([new Uint8Array(10)], "laudo.pdf", { type: "application/pdf" }),
    },
    care: {
      types: ["Psicologia"],
    },
    bpc: false,
    householdIncome: "R$ 1.500,00",
  };

  it("Additionals aceita lista vazia ou preenchida de vacinas", () => {
    expect(Additionals.safeParse({ ...validAdditionalsBase, vaccines: [] }).success).toBe(true);
    expect(Additionals.safeParse({ ...validAdditionalsBase, vaccines: ["BCG"] }).success).toBe(
      true,
    );
  });

  it("EditAdditionals aceita objeto vazio na edição sem exigir vacinas ou alergias", () => {
    expect(EditAdditionals.safeParse({}).success).toBe(true);
    expect(EditAdditionals.safeParse({ vaccines: [], allergies: "Poeira" }).success).toBe(true);
  });

  it("annualRegistryFormSchema aceita lista vazia ou preenchida de vacinas", () => {
    const base = {
      year: "2026",
      bpc: "false" as const,
      familyIncome: "R$ 1.500,00",
      diseases: "",
      continuousMedication: "Losartana",
      allergies: "Poeira",
      disorders: [{ name: "TEA" }],
      serviceTypes: [{ area: "Psicologia" }],
    };

    expect(annualRegistryFormSchema.safeParse({ ...base, vaccines: [] }).success).toBe(true);
    expect(
      annualRegistryFormSchema.safeParse({ ...base, vaccines: [{ name: "BCG" }] }).success,
    ).toBe(true);
  });

  it("mapRegistryToFormValues lê vacinas e alergias do registro anual e limpa 'Não informado'", () => {
    const baseRegistry = {
      bpc: false,
      familyIncome: 1500,
      diseases: null,
      continuousMedication: "Losartana",
    };

    expect(
      mapRegistryToFormValues("2026", { ...baseRegistry, vaccines: [] }).vaccines,
    ).toEqual([]);
    expect(
      mapRegistryToFormValues("2026", { ...baseRegistry, vaccines: undefined }).vaccines,
    ).toEqual([]);
    expect(
      mapRegistryToFormValues("2026", {
        ...baseRegistry,
        vaccines: [{ name: "Não informado" }, { name: "   " }],
      }).vaccines,
    ).toEqual([]);
    expect(
      mapRegistryToFormValues("2026", {
        ...baseRegistry,
        vaccines: [{ name: "BCG" }],
      }).vaccines,
    ).toEqual([{ name: "BCG" }]);

    expect(
      mapRegistryToFormValues("2026", { ...baseRegistry, allergies: null }).allergies,
    ).toBe("");
    expect(
      mapRegistryToFormValues("2026", { ...baseRegistry, allergies: "Não informado" }).allergies,
    ).toBe("");
    expect(
      mapRegistryToFormValues("2026", { ...baseRegistry, allergies: "   " }).allergies,
    ).toBe("");
    expect(
      mapRegistryToFormValues("2026", { ...baseRegistry, allergies: "Lactose" }).allergies,
    ).toBe("Lactose");
  });
});

describe("Contato de emergência do responsável opcional (#1158)", () => {
  const validGuardianBase = {
    name: "Maria da Silva",
    kinship: "Mãe",
    address: {
      cep: "58135-000",
      state: "PB" as const,
      city: "Esperança",
      neighborhood: "Centro",
      street: "Rua A",
      number: "100",
      complement: "Casa",
    },
  };

  it("aceita contato de emergência vazio, só espaços ou omitido", () => {
    expect(Guardian.safeParse({ ...validGuardianBase, contact: "" }).success).toBe(true);
    expect(Guardian.safeParse({ ...validGuardianBase, contact: "   " }).success).toBe(true);
    expect(Guardian.safeParse({ ...validGuardianBase }).success).toBe(true);
  });

  it("aceita contato de emergência preenchido com formato válido", () => {
    expect(
      Guardian.safeParse({ ...validGuardianBase, contact: "(83) 99999-9999" }).success,
    ).toBe(true);
    expect(
      Guardian.safeParse({ ...validGuardianBase, contact: "(83) 3361-1234" }).success,
    ).toBe(true);
  });

  it("rejeita contato de emergência preenchido com formato inválido", () => {
    const result = Guardian.safeParse({ ...validGuardianBase, contact: "(83) 123" });
    expect(result.success).toBe(false);
    if (!result.success) {
      expect(result.error.issues[0].message).toBe("Número de telefone inválido");
    }
  });
});

describe("Campo Profissão do parente opcional (#1157)", () => {
  const validKinshipBase = {
    rg: "",
    cpf: "529.982.247-25",
    alive: true,
    name: "Maria da Silva",
    type: "Mãe",
  };

  it("aceita profissão vazia, omitida ou apenas espaços", () => {
    expect(Kinship.safeParse({ ...validKinshipBase, occupation: "" }).success).toBe(true);
    expect(Kinship.safeParse({ ...validKinshipBase }).success).toBe(true);
    expect(Kinship.safeParse({ ...validKinshipBase, occupation: "   " }).success).toBe(true);
  });

  it("recusa profissão com menos de 2 caracteres úteis quando preenchida", () => {
    const singleChar = Kinship.safeParse({ ...validKinshipBase, occupation: "A" });
    expect(singleChar.success).toBe(false);
    if (!singleChar.success) {
      expect(singleChar.error.issues[0].message).toBe("Profissão inválida");
    }

    const paddedSingleChar = Kinship.safeParse({ ...validKinshipBase, occupation: " A " });
    expect(paddedSingleChar.success).toBe(false);
  });

  it("aceita profissão com 2 ou mais caracteres", () => {
    expect(Kinship.safeParse({ ...validKinshipBase, occupation: "AB" }).success).toBe(true);
    expect(Kinship.safeParse({ ...validKinshipBase, occupation: "Agricultora" }).success).toBe(true);
  });
});
