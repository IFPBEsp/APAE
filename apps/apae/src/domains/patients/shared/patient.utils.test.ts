import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { initialState } from "@/domains/patients/hooks/register-context/reducer";
import type { MembersRegisterState } from "@/domains/patients/hooks/register-context/types";
import {
  buildCreatePatientFormData,
  buildPatientPayload,
  draftNeedsFileWarning,
  getPatientRoleLabel,
  getStepForBackendField,
  hasRequiredRegistrationFiles,
  mapParentProfessionToForm,
} from "./patient.utils";
import { MembersRegisterStep } from "../hooks/register-context/types";

const buildState = (
  birth: Partial<MembersRegisterState["personal"]["birth"]>,
): MembersRegisterState => ({
  ...initialState,
  personal: {
    ...initialState.personal,
    birth: { ...initialState.personal.birth, ...birth },
  },
});

describe("buildCreatePatientFormData", () => {
  beforeEach(() => {
    vi.useFakeTimers({ toFake: ["Date"] });
    vi.setSystemTime(new Date(2026, 1, 3, 23, 30));
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it("envia o payload completo como JSON com a data civil de cadastro", async () => {
    const state = buildState({
      certificate: "12345",
      date: new Date(2010, 0, 2),
    });
    const patient = buildCreatePatientFormData(state).get("patient");

    expect(patient).toBeInstanceOf(Blob);
    expect(patient).toHaveProperty("type", "application/json");

    const json = await new Promise<string>((resolve, reject) => {
      const reader = new FileReader();
      reader.onload = () => resolve(String(reader.result));
      reader.onerror = () => reject(reader.error);
      reader.readAsText(patient as Blob);
    });

    expect(JSON.parse(json)).toStrictEqual({
      ...buildPatientPayload(state),
      registrationDate: "2026-02-03",
    });
  });

  it("inclui os quatro arquivos nas partes correspondentes", () => {
    const photo = new File(["foto"], "foto.png");
    const cpfFile = new File(["CPF"], "cpf.pdf");
    const birthCertificate = new File(["certidão"], "certidao.pdf");
    const report = new File(["laudo"], "laudo.pdf");
    const state = buildState({ file: birthCertificate });

    const formData = buildCreatePatientFormData({
      ...state,
      personal: { ...state.personal, cpfFile },
      profile: { ...state.profile, photo },
      additionals: {
        ...state.additionals,
        disability: { ...state.additionals.disability, report },
      },
    });

    expect([...formData.keys()]).toEqual([
      "patient",
      "photo",
      "cpf",
      "birth_certificate",
      "reports",
    ]);
    expect(formData.get("photo")).toBe(photo);
    expect(formData.get("cpf")).toBe(cpfFile);
    expect(formData.get("birth_certificate")).toBe(birthCertificate);
    expect(formData.get("reports")).toBe(report);
  });

  it.each([undefined, null, "https://exemplo.com/anexo.pdf", { name: "anexo.pdf" }])(
    "omite anexos que não são File (%j)",
    (value) => {
      const attachment = value as File | undefined;
      const state = buildState({ file: attachment });

      const formData = buildCreatePatientFormData({
        ...state,
        personal: { ...state.personal, cpfFile: attachment },
        profile: { ...state.profile, photo: attachment },
        additionals: {
          ...state.additionals,
          disability: { ...state.additionals.disability, report: attachment },
        },
      });

      expect([...formData.keys()]).toEqual(["patient"]);
    },
  );
});

describe("buildPatientPayload - certidão (#1132)", () => {
  it("envia cartório, fls e livro digitados", () => {
    const payload = buildPatientPayload(
      buildState({
        certificate: "12345",
        registryOffice: "Cartório X",
        fls: "10",
        book: "A-1",
      }),
    );

    expect(payload.registryOffice).toBe("Cartório X");
    expect(payload.fls).toBe("10");
    expect(payload.book).toBe("A-1");
  });

  it("envia null quando cartório, fls e livro estão vazios", () => {
    const payload = buildPatientPayload(
      buildState({
        certificate: "1".repeat(32),
        registryOffice: "",
        fls: "",
        book: "",
      }),
    );

    expect(payload.registryOffice).toBeNull();
    expect(payload.fls).toBeNull();
    expect(payload.book).toBeNull();
  });

  it("envia null quando os campos não foram definidos ou só têm espaços", () => {
    const payload = buildPatientPayload(
      buildState({ certificate: "12345", registryOffice: "  ", fls: undefined }),
    );

    expect(payload.registryOffice).toBeNull();
    expect(payload.fls).toBeNull();
  });

  it("não substitui certidão vazia por '0'", () => {
    const payload = buildPatientPayload(buildState({ certificate: "" }));
    expect(payload.birthCertificateNumber).toBe("");
  });

  it("mantém o número da certidão informado", () => {
    const payload = buildPatientPayload(buildState({ certificate: "12345" }));
    expect(payload.birthCertificateNumber).toBe("12345");
  });
});

describe("getStepForBackendField", () => {
  it("mapeia reports para Informações Adicionais", () => {
    expect(getStepForBackendField("reports")).toBe(
      MembersRegisterStep.ADDITIONALS,
    );
  });

  it("exige o laudo médico antes do cadastro", () => {
    expect(
      hasRequiredRegistrationFiles({
        disability: { report: new File(["laudo"], "laudo.pdf"), types: [] },
      }),
    ).toBe(true);

    expect(
      hasRequiredRegistrationFiles({
        disability: { report: undefined, types: [] },
      }),
    ).toBe(false);
  });

  it("avisa quando um rascunho recuperado já passou de Informações Adicionais", () => {
    expect(draftNeedsFileWarning(MembersRegisterStep.PROFILE)).toBe(true);
    expect(draftNeedsFileWarning(MembersRegisterStep.ADDITIONALS)).toBe(false);
    expect(draftNeedsFileWarning(MembersRegisterStep.GUARDIAN)).toBe(false);
  });
});

describe("buildPatientPayload - doenças opcional (#1151)", () => {
  const buildWithDiseases = (diseases?: string): MembersRegisterState => ({
    ...initialState,
    additionals: {
      ...initialState.additionals,
      diseases,
    },
  });

  it("envia null (e não 'Nenhuma') quando doenças está vazio, só espaços ou indefinido", () => {
    expect(buildPatientPayload(buildWithDiseases("")).annualRegistry.diseases).toBeNull();
    expect(buildPatientPayload(buildWithDiseases("   ")).annualRegistry.diseases).toBeNull();
    expect(buildPatientPayload(buildWithDiseases(undefined)).annualRegistry.diseases).toBeNull();
  });

  it("envia o valor informado quando doenças é preenchido", () => {
    const payload = buildPatientPayload(buildWithDiseases("Diabetes, Catapora"));
    expect(payload.annualRegistry.diseases).toBe("Diabetes, Catapora");
  });
});

describe("buildPatientPayload - CPF opcional do parente (#1156)", () => {
  it("envia null quando o CPF do parente está vazio", () => {
    const state: MembersRegisterState = {
      ...initialState,
      kinships: [
        {
          name: "João da Silva",
          cpf: "",
          rg: "",
          occupation: "Professor",
          alive: true,
          type: "Pai",
        },
      ],
    };

    expect(buildPatientPayload(state).parents[0].cpf).toBeNull();
  });
});

describe("buildPatientPayload - vacinas e alergias no registro anual (#1154 / #1277)", () => {
  const buildWithVaccines = (vaccines: string[]): MembersRegisterState => ({
    ...initialState,
    additionals: {
      ...initialState.additionals,
      vaccines,
    },
  });

  const buildWithAllergies = (allergies: string): MembersRegisterState => ({
    ...initialState,
    additionals: {
      ...initialState.additionals,
      allergies,
    },
  });

  it("envia array vazio (nunca null) em annualRegistry.vaccines e omite vaccineNames/allergies da raiz", () => {
    const payload = buildPatientPayload(buildWithVaccines([]));
    expect(payload.annualRegistry.vaccines).toEqual([]);
    expect(payload.annualRegistry.vaccines).not.toBeNull();
    expect("vaccineNames" in payload).toBe(false);
    expect("allergies" in payload).toBe(false);
  });

  it("ignora itens vazios ou 'Não informado' e preserva vacinas válidas em annualRegistry.vaccines", () => {
    const payload = buildPatientPayload(
      buildWithVaccines(["", "   ", "Não informado", "BCG", "Poliomielite"]),
    );
    expect(payload.annualRegistry.vaccines).toEqual([
      { name: "BCG" },
      { name: "Poliomielite" },
    ]);
  });

  it("envia null em annualRegistry.allergies quando vazio ou só espaços e faz trim quando preenchido", () => {
    expect(buildPatientPayload(buildWithAllergies("")).annualRegistry.allergies).toBeNull();
    expect(buildPatientPayload(buildWithAllergies("   ")).annualRegistry.allergies).toBeNull();
    expect(buildPatientPayload(buildWithAllergies("  Lactose  ")).annualRegistry.allergies).toBe(
      "Lactose",
    );
  });
});

describe("buildPatientPayload - contato de emergência do responsável opcional (#1158)", () => {
  const buildWithGuardianContact = (contact?: string): MembersRegisterState => ({
    ...initialState,
    guardian: {
      ...initialState.guardian,
      contact: contact as string,
    },
  });

  it("envia null (e não 'Não informado') quando o contato do responsável está vazio, só espaços ou indefinido", () => {
    expect(buildPatientPayload(buildWithGuardianContact("")).guardian.contact).toBeNull();
    expect(buildPatientPayload(buildWithGuardianContact("   ")).guardian.contact).toBeNull();
    expect(buildPatientPayload(buildWithGuardianContact(undefined)).guardian.contact).toBeNull();
  });

  it("envia o telefone formatado quando o contato do responsável é informado", () => {
    const payload = buildPatientPayload(buildWithGuardianContact("(83) 99999-9999"));
    expect(payload.guardian.contact).toBe("(83) 99999-9999");
  });
});

describe("buildPatientPayload e edição - profissão do parente opcional (#1157)", () => {
  const buildWithOccupation = (occupation?: string): MembersRegisterState => ({
    ...initialState,
    kinships: [
      {
        name: "Maria da Silva",
        rg: "",
        cpf: "529.982.247-25",
        alive: true,
        occupation,
        type: "Mãe",
      },
    ],
  });

  it("envia null (e não 'Não informado') quando occupation está vazio, só espaços ou indefinido", () => {
    expect(buildPatientPayload(buildWithOccupation("")).parents[0].profession).toBeNull();
    expect(buildPatientPayload(buildWithOccupation("   ")).parents[0].profession).toBeNull();
    expect(buildPatientPayload(buildWithOccupation(undefined)).parents[0].profession).toBeNull();
  });

  it("envia a profissão com trim quando preenchida", () => {
    expect(buildPatientPayload(buildWithOccupation("Agricultora")).parents[0].profession).toBe(
      "Agricultora",
    );
    expect(buildPatientPayload(buildWithOccupation("  Professor  ")).parents[0].profession).toBe(
      "Professor",
    );
  });

  it("mapParentProfessionToForm abre vazio quando profession é null, vazio ou 'Não informado'", () => {
    expect(mapParentProfessionToForm(null)).toBe("");
    expect(mapParentProfessionToForm(undefined)).toBe("");
    expect(mapParentProfessionToForm("")).toBe("");
    expect(mapParentProfessionToForm("   ")).toBe("");
    expect(mapParentProfessionToForm("Não informado")).toBe("");
    expect(mapParentProfessionToForm("Agricultora")).toBe("Agricultora");
  });
});

describe("Função do cadastro: paciente, aluno ou os dois", () => {
  it("envia isPatient e isStudent para quem é apenas aluno", () => {
    const state: MembersRegisterState = {
      ...initialState,
      profile: { ...initialState.profile, isPatient: false, isStudent: true },
    };

    const payload = buildPatientPayload(state);

    expect(payload.isPatient).toBe(false);
    expect(payload.isStudent).toBe(true);
  });

  it("começa como paciente e não aluno", () => {
    const payload = buildPatientPayload(initialState);

    expect(payload.isPatient).toBe(true);
    expect(payload.isStudent).toBe(false);
  });

  it.each([
    [{ isPatient: true, isStudent: false }, "Paciente"],
    [{ isPatient: false, isStudent: true }, "Aluno"],
    [{ isPatient: true, isStudent: true }, "Paciente e Aluno"],
    [{ isStudent: true }, "Paciente e Aluno"],
    [{ isStudent: false }, "Paciente"],
  ])("mostra o rótulo certo para %o", (person, label) => {
    expect(getPatientRoleLabel(person)).toBe(label);
  });
});
