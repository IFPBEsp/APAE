import { beforeEach, describe, expect, it, vi } from "vitest";
import type { Page } from "@/lib/pagination";
import type { Professional } from "./professional.types";

const { bffFetchJsonMock } = vi.hoisted(() => ({ bffFetchJsonMock: vi.fn() }));

vi.mock("@/lib/bff-client", () => ({
  bffFetch: vi.fn(),
  bffFetchJson: bffFetchJsonMock,
}));

import { getHealthProfessionals } from "./professional.api";

function makeProfessional(index: number): Professional {
  return {
    id: `prof-${index}`,
    name: `Profissional ${index}`,
  } as Professional;
}

describe("getHealthProfessionals", () => {
  beforeEach(() => {
    bffFetchJsonMock.mockReset();
  });

  it("carrega mais de 50 páginas sem teto fixo e repassa ativo=true", async () => {
    const totalPages = 55;

    bffFetchJsonMock.mockImplementation(async (url: string) => {
      const [, query = ""] = url.split("?");
      const params = new URLSearchParams(query);
      const page = Number(params.get("page"));
      const item = makeProfessional(page);
      return {
        content: [item],
        totalElements: totalPages,
        totalPages,
        size: 1,
        length: 1,
        number: page,
        first: page === 0,
        last: page === totalPages - 1,
        empty: false,
      } as Page<Professional>;
    });

    const result = await getHealthProfessionals({ active: true });

    expect(bffFetchJsonMock).toHaveBeenCalledTimes(totalPages);
    expect(result).toHaveLength(totalPages);
    expect(result[0].id).toBe("prof-0");
    expect(result[54].id).toBe("prof-54");

    const firstUrl = bffFetchJsonMock.mock.calls[0][0] as string;
    const [path, firstQuery = ""] = firstUrl.split("?");
    const firstParams = new URLSearchParams(firstQuery);
    expect(path).toBe("/apae-geral/api/professionals");
    expect(firstParams.get("ativo")).toBe("true");
    expect(firstParams.get("page")).toBe("0");
    expect(firstParams.get("size")).toBe("100");

    const lastUrl = bffFetchJsonMock.mock.calls[54][0] as string;
    const [, lastQuery = ""] = lastUrl.split("?");
    const lastParams = new URLSearchParams(lastQuery);
    expect(lastParams.get("ativo")).toBe("true");
    expect(lastParams.get("page")).toBe("54");
    expect(lastParams.get("size")).toBe("100");
  });
});
