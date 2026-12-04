import { describe, it, expect } from "vitest";
import { vaccineFormSchema } from "./vaccines.schema";

describe("vaccineFormSchema", () => {
  it("aceita nome preenchido", () => {
    const result = vaccineFormSchema.safeParse({ name: "Hepatite B" });
    expect(result.success).toBe(true);
  });

  it("rejeita nome vazio com a mensagem 'O nome é obrigatório.'", () => {
    const result = vaccineFormSchema.safeParse({ name: "" });
    expect(result.success).toBe(false);
    expect(result.error?.issues[0].message).toBe("O nome é obrigatório.");
  });
});
