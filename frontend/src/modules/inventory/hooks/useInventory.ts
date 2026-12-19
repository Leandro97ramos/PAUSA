import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { inventoryService } from '../services/inventoryService';
import type {
  BulkPriceUpdatePayload,
  CreateProductPayload,
  RoundingDirection,
  RoundingUnit,
  UpdateProductPayload,
} from '../types/inventory.types';

export function useInventoryList(q: string, soloStockCritico: boolean, includeHidden: boolean) {
  return useQuery({
    queryKey: ['inventory', 'list', q, soloStockCritico, includeHidden],
    queryFn: () =>
      inventoryService.listProducts({ q, soloStockCritico, includeHidden, size: 100 }),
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
  if (direction === 'ARRIBA') return Math.ceil(raw / step) * step;
  return Math.floor(raw / step) * step;
}
