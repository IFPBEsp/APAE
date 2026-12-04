import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import {
  clearAllPatientDrafts,
  editDraftKey,
  loadDraft,
  loadPatientDraft,
  purgeForeignDrafts,
  registerDraftKey,
  saveDraft,
} from "./draft-storage";

const USER_A = "user-a";
const USER_B = "user-b";
const REGISTER = registerDraftKey();

// Lê a entrada crua do localStorage, para conferir o que ficou gravado
const stored = (key: string) => {
  const raw = localStorage.getItem(key);
  return raw === null ? null : JSON.parse(raw);
};

beforeEach(() => localStorage.clear());
afterEach(() => vi.restoreAllMocks());

describe("chaves de rascunho", () => {
  it("mantém o formato das chaves de cadastro e edição", () => {
    expect(registerDraftKey()).toBe("apae_register_cache");
    expect(editDraftKey(42)).toBe("apae_edit_cache_42");
  });
});

describe("saveDraft", () => {
  it("grava o rascunho do cadastro com o ownerId", () => {
    saveDraft(REGISTER, USER_A, { nome: "Maria" });
    expect(stored(REGISTER)).toEqual({ ownerId: USER_A, data: { nome: "Maria" } });
  });

  it("grava o rascunho da edição com o ownerId", () => {
    saveDraft(editDraftKey(1), USER_A, { nome: "João" });
    expect(stored(editDraftKey(1))).toEqual({ ownerId: USER_A, data: { nome: "João" } });
  });

  it("não lança exceção quando a gravação falha", () => {
    const warn = vi.spyOn(console, "warn").mockImplementation(() => {});
    vi.spyOn(Storage.prototype, "setItem").mockImplementation(() => {
      throw new DOMException("cheio", "QuotaExceededError");
    });

    expect(() => saveDraft(REGISTER, USER_A, { nome: "Maria" })).not.toThrow();
    expect(warn).toHaveBeenCalled();
    expect(localStorage.getItem(REGISTER)).toBeNull();
  });
});

describe("loadDraft", () => {
  it.each([
    ["cadastro", REGISTER],
    ["edição", editDraftKey(7)],
  ])("devolve o rascunho do próprio usuário (%s)", (_, key) => {
    saveDraft(key, USER_A, { nome: "Maria" });
    expect(loadDraft(key, USER_A)).toEqual({ nome: "Maria" });
    expect(stored(key)).toEqual({ ownerId: USER_A, data: { nome: "Maria" } });
  });

  it("não devolve o rascunho de outro usuário e remove a entrada", () => {
    saveDraft(REGISTER, USER_A, { nome: "Maria" });

    expect(loadDraft(REGISTER, USER_B)).toBeNull();
    expect(localStorage.getItem(REGISTER)).toBeNull();
  });

  it("devolve null quando não há entrada", () => {
    expect(loadDraft(REGISTER, USER_A)).toBeNull();
    expect(localStorage.length).toBe(0);
  });

  it.each([
    ["JSON inválido", "{nao-e-json"],
    ["sem ownerId", JSON.stringify({ data: { nome: "Maria" } })],
    ["sem dados", JSON.stringify({ ownerId: USER_A })],
    ["valor null", "null"],
  ])("devolve null e remove a entrada com %s", (_, raw) => {
    localStorage.setItem(REGISTER, raw);

    expect(loadDraft(REGISTER, USER_A)).toBeNull();
    expect(localStorage.getItem(REGISTER)).toBeNull();
  });
});

describe("loadPatientDraft", () => {
  it.each([
    ["patient", false],
    ["student", true],
  ])("converte o vínculo legado %s", (role, isStudent) => {
    saveDraft(REGISTER, USER_A, { profile: { role }, step: "profile" });

    expect(loadPatientDraft(REGISTER, USER_A)).toEqual({
      profile: { isPatient: true, isStudent, photo: undefined },
      step: "profile",
    });
  });

  it("preserva um rascunho de aluno sem vínculo de paciente", () => {
    const key = editDraftKey(7);
    saveDraft(key, USER_A, { profile: { isPatient: false, isStudent: true } });

    expect(loadPatientDraft(key, USER_A)?.profile).toEqual({
      isPatient: false,
      isStudent: true,
      photo: undefined,
    });
  });
});

describe("purgeForeignDrafts", () => {
  it("mantém os rascunhos do usuário atual e remove os de outros e os corrompidos", () => {
    saveDraft(REGISTER, USER_A, { nome: "Cadastro A" });
    saveDraft(editDraftKey(1), USER_A, { nome: "Edição A" });
    saveDraft(editDraftKey(2), USER_B, { nome: "Edição B" });
    localStorage.setItem(editDraftKey(3), "{corrompido");
    localStorage.setItem(editDraftKey(4), JSON.stringify({ data: { nome: "Sem dono" } }));
    localStorage.setItem("apae_theme", "dark");

    purgeForeignDrafts(USER_A);

    expect(stored(REGISTER)).toEqual({ ownerId: USER_A, data: { nome: "Cadastro A" } });
    expect(stored(editDraftKey(1))).toEqual({ ownerId: USER_A, data: { nome: "Edição A" } });
    expect(localStorage.getItem(editDraftKey(2))).toBeNull();
    expect(localStorage.getItem(editDraftKey(3))).toBeNull();
    expect(localStorage.getItem(editDraftKey(4))).toBeNull();
    expect(localStorage.getItem("apae_theme")).toBe("dark");
    expect(localStorage.length).toBe(3);
  });

  it("remove o rascunho de cadastro de outro usuário", () => {
    saveDraft(REGISTER, USER_B, { nome: "Cadastro B" });

    purgeForeignDrafts(USER_A);

    expect(localStorage.getItem(REGISTER)).toBeNull();
  });
});

describe("clearAllPatientDrafts", () => {
  it("remove o cadastro e todas as edições e mantém chaves de outras funcionalidades", () => {
    saveDraft(REGISTER, USER_A, { nome: "Cadastro" });
    saveDraft(editDraftKey(1), USER_A, { nome: "Edição 1" });
    saveDraft(editDraftKey(2), USER_B, { nome: "Edição 2" });
    saveDraft(editDraftKey(99), USER_A, { nome: "Edição 99" });
    localStorage.setItem("apae_session_id", "abc");
    localStorage.setItem("theme", "dark");
    // Não começa com "apae_edit_cache_" (falta o "_" final): não é rascunho
    localStorage.setItem("apae_edit_cache", "outro");

    clearAllPatientDrafts();

    expect(localStorage.getItem(REGISTER)).toBeNull();
    expect(localStorage.getItem(editDraftKey(1))).toBeNull();
    expect(localStorage.getItem(editDraftKey(2))).toBeNull();
    expect(localStorage.getItem(editDraftKey(99))).toBeNull();
    expect(localStorage.getItem("apae_session_id")).toBe("abc");
    expect(localStorage.getItem("theme")).toBe("dark");
    expect(localStorage.getItem("apae_edit_cache")).toBe("outro");
    expect(localStorage.length).toBe(3);
  });
});
