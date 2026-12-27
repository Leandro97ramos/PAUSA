import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { inventoryService } from '../services/inventoryService';
import type {
  BulkPriceUpdatePayload,
  CreateProductPayload,
  RestockProductsPayload,
  RoundingDirection,
  RoundingUnit,
  UpdateProductPayload,
} from '../types/inventory.types';

export function useInventoryList(
  q: string,
  soloStockCritico: boolean,
  includeHidden: boolean,
  options?: { categoriaId?: number | null; marcaId?: number | null }
) {
  const categoriaId = options?.categoriaId ?? undefined;
  const marcaId = options?.marcaId ?? undefined;
  return useQuery({
    queryKey: ['inventory', 'list', q, soloStockCritico, includeHidden, categoriaId, marcaId],
    queryFn: () =>
      inventoryService.listProducts({
        q,
        soloStockCritico,
        includeHidden,
        categoriaId,
        marcaId,
        size: 100,
      }),
  });
}

export function usePriceHistory(productId: number | null) {
  return useQuery({
    queryKey: ['inventory', 'price-history', productId],
    queryFn: () => inventoryService.getPriceHistory(productId!),
    enabled: productId !== null,
  });
}

export function useCreateProduct() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: CreateProductPayload) => inventoryService.createProduct(payload),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['inventory'] });
    },
  });
}

export function useUpdateProduct() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, payload }: { id: number; payload: UpdateProductPayload }) =>
      inventoryService.updateProduct(id, payload),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['inventory'] });
    },
  });
}

export function useDeactivateProduct() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => inventoryService.deactivateProduct(id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['inventory'] });
      queryClient.invalidateQueries({ queryKey: ['reports'] });
    },
  });
}

export function useReactivateProduct() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => inventoryService.reactivateProduct(id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['inventory'] });
      queryClient.invalidateQueries({ queryKey: ['reports'] });
    },
  });
}

export function useBulkPriceUpdate() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: BulkPriceUpdatePayload) =>
      inventoryService.bulkPriceUpdate(payload),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['inventory'] });
    },
  });
}

export function useImportProductsCsv() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (file: File) => inventoryService.importCsv(file),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['inventory'] });
      queryClient.invalidateQueries({ queryKey: ['config', 'catalogue'] });
    },
  });
}

export function useRestockProducts() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: RestockProductsPayload) => inventoryService.restockProducts(payload),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['inventory'] });
      queryClient.invalidateQueries({ queryKey: ['reports'] });
    },
  });
}

export function applyClientRounding(
  amount: number,
  direction: RoundingDirection,
  multiplo: number
): number {
  if (!Number.isFinite(amount)) return 0;
  if (direction === 'NINGUNO' || !Number.isFinite(multiplo) || multiplo <= 0) {
    return Math.round(amount * 100) / 100;
  }
  const scaled = amount / multiplo;
  let rounded: number;
  switch (direction) {
    case 'ARRIBA':
      rounded = Math.ceil(scaled - 1e-9) * multiplo;
      break;
    case 'ABAJO':
      rounded = Math.floor(scaled + 1e-9) * multiplo;
      break;
    case 'CERCANO':
      rounded = Math.floor(scaled + 0.5 + 1e-9) * multiplo;
      break;
    default:
      rounded = amount;
  }
  return Math.round(rounded * 100) / 100;
}

export function computeClientPreviewPriceByMultiple(
  costo: number,
  margen: number,
  direction: RoundingDirection,
  multiplo: number
): number {
  const raw = costo * (1 + margen / 100);
  return applyClientRounding(raw, direction, multiplo);
}

export function computeClientPreviewPrice(
  costo: number,
  margen: number,
  direction: RoundingDirection,
  unit: RoundingUnit
): number {
  const raw = costo * (1 + margen / 100);
  if (direction === 'NINGUNO' || unit === 'NINGUNA') {
    return Math.round(raw * 100) / 100;
  }
  const step = unit === 'DECENA' ? 10 : 100;
  return applyClientRounding(raw, direction, step);
}

export function computeClientMarginFromFinalPrice(
  costo: number,
  precioFinal: number
): number | null {
  if (!Number.isFinite(costo) || costo <= 0 || !Number.isFinite(precioFinal) || precioFinal < 0) {
    return null;
  }
  const margin = (precioFinal / costo - 1) * 100;
  return Math.round(margin * 10000) / 10000;
}
