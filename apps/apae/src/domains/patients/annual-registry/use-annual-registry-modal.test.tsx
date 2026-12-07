import { act, renderHook, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { useAnnualRegistryModal } from "./use-annual-registry-modal";
import type { AnnualRegistry } from "./annual-registry.types";

const mockFetchDocumentsApi = vi.fn();
const mockFetchLatestAnnualRegistryApi = vi.fn();
const mockCreateAnnualRegistryApi = vi.fn();
const mockUpdateAnnualRegistryApi = vi.fn();
const mockBffFetch = vi.fn();

vi.mock("./annual-registry.api", () => ({
  fetchDocumentsApi: (...args: unknown[]) => mockFetchDocumentsApi(...args),
  fetchLatestAnnualRegistryApi: (...args: unknown[]) => mockFetchLatestAnnualRegistryApi(...args),
  uploadDocumentApi: vi.fn(),
  createAnnualRegistryApi: (...args: unknown[]) => mockCreateAnnualRegistryApi(...args),
  updateAnnualRegistryApi: (...args: unknown[]) => mockUpdateAnnualRegistryApi(...args),
}));

vi.mock("@/lib/bff-client", () => ({
  bffFetch: (...args: unknown[]) => mockBffFetch(...args),
}));

vi.mock("react-toastify", () => ({
  toast: {
    dismiss: vi.fn(),
    success: vi.fn(),
    error: vi.fn(),
  },
}));

describe("useAnnualRegistryModal (#1277)", () => {
  const patientId = "patient-123";

  beforeEach(() => {
    vi.clearAllMocks();
    mockFetchDocumentsApi.mockResolvedValue([]);
  });

  it("no modo edit, carrega vacinas e alergias de initialData, envia no PUT do registro anual e não chama PUT /patients/{id}", async () => {
    const onClose = vi.fn();
    const initialData: AnnualRegistry = {
      id: "registry-2025",
      bpc: true,
      familyIncome: 2000,
      diseases: "Asma",
      allergies: "Lactose",
      continuousMedication: "Bombinha",
      disorders: [{ id: "d-1", name: "TEA" }],
      serviceAreas: [{ id: 1, area: "Psicologia" }],
      vaccines: [{ id: "v-1", name: "BCG" }],
    };

    mockUpdateAnnualRegistryApi.mockResolvedValue({ ok: true } as Response);

    const { result } = renderHook(() =>
      useAnnualRegistryModal({
        isOpen: true,
        patientId,
        currentYear: "2025",
        initialData,
        mode: "edit",
        onClose,
      }),
    );

    await waitFor(() => {
      expect(result.current.isLoadingInitialData).toBe(false);
    });

    expect(result.current.form.getValues("allergies")).toBe("Lactose");
    expect(result.current.form.getValues("vaccines")).toEqual([{ id: "v-1", name: "BCG" }]);

    await act(async () => {
      await result.current.onSubmit({
        ...result.current.form.getValues(),
        allergies: "Poeira",
        vaccines: [{ id: "v-2", name: "Poliomielite" }],
      });
    });

    expect(mockUpdateAnnualRegistryApi).toHaveBeenCalledTimes(1);
    expect(mockUpdateAnnualRegistryApi).toHaveBeenCalledWith(
      patientId,
      "registry-2025",
      expect.objectContaining({
        allergies: "Poeira",
        vaccines: [{ id: "v-2", name: "Poliomielite" }],
      }),
    );
    expect(mockCreateAnnualRegistryApi).not.toHaveBeenCalled();
    expect(mockBffFetch).not.toHaveBeenCalled();
    expect(onClose).toHaveBeenCalledWith(undefined);
  });

  it("no modo create (Novo Ano), pré-preenche vacinas e alergias do último registro anual e envia no POST sem chamar PUT /patients/{id}", async () => {
    const onClose = vi.fn();
    const latestRegistry: AnnualRegistry = {
      id: "registry-2025",
      bpc: false,
      familyIncome: 1800,
      diseases: "Nenhuma",
      allergies: "Amendoim",
      continuousMedication: null,
      disorders: [{ id: "d-1", name: "TEA" }],
      serviceAreas: [{ id: 1, area: "Fisioterapia" }],
      vaccines: [{ id: "v-1", name: "BCG" }],
    };

    mockFetchLatestAnnualRegistryApi.mockResolvedValue(latestRegistry);
    mockCreateAnnualRegistryApi.mockResolvedValue({ ok: true } as Response);

    const { result } = renderHook(() =>
      useAnnualRegistryModal({
        isOpen: true,
        patientId,
        currentYear: "2025",
        initialData: null,
        mode: "create",
        onClose,
      }),
    );

    await waitFor(() => {
      expect(result.current.isLoadingInitialData).toBe(false);
    });

    expect(mockFetchLatestAnnualRegistryApi).toHaveBeenCalledWith(patientId);
    expect(result.current.form.getValues("allergies")).toBe("Amendoim");
    expect(result.current.form.getValues("vaccines")).toEqual([{ id: "v-1", name: "BCG" }]);

    await act(async () => {
      await result.current.onSubmit({
        ...result.current.form.getValues(),
        year: "2026",
        allergies: "Glúten",
        vaccines: [
          { id: "v-1", name: "BCG" },
          { id: "v-3", name: "Hepatite B" },
        ],
      });
    });

    expect(mockCreateAnnualRegistryApi).toHaveBeenCalledTimes(1);
    expect(mockCreateAnnualRegistryApi).toHaveBeenCalledWith(
      patientId,
      expect.objectContaining({
        year: 2026,
        allergies: "Glúten",
        vaccines: [
          { id: "v-1", name: "BCG" },
          { id: "v-3", name: "Hepatite B" },
        ],
      }),
    );
    expect(mockUpdateAnnualRegistryApi).not.toHaveBeenCalled();
    expect(mockBffFetch).not.toHaveBeenCalled();
    expect(onClose).toHaveBeenCalledWith("2026");
  });
});
