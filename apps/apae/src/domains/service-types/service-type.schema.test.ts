import { describe, expect, it } from "vitest";
import { createServiceTypeSchema, updateServiceTypeSchema } from "./service-type.schema";

describe("service type schemas", () => {
  it("rejects an empty area for creation and update", () => {
    expect(createServiceTypeSchema.safeParse({ area: "" }).success).toBe(false);
    expect(updateServiceTypeSchema.safeParse({ area: "" }).success).toBe(false);
  });

  it("accepts a non-empty area for creation and update", () => {
    expect(createServiceTypeSchema.parse({ area: "Fonoaudiologia" })).toEqual({ area: "Fonoaudiologia" });
    expect(updateServiceTypeSchema.parse({ area: "Psicologia" })).toEqual({ area: "Psicologia" });
  });
});
