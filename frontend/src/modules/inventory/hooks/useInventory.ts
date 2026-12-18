import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { inventoryService } from '../services/inventoryService';
import type {
  BulkPriceUpdatePayload,
  ProductMutationPayload,
} from '../types/inventory.types';

export function useInventoryList(q: string, criticalOnly: boolean, includeHidden: boolean) {
  return useQuery({
    queryKey: ['inventory', 'list', q, criticalOnly, includeHidden],
    queryFn: () => inventoryService.listProducts({ q, criticalOnly, includeHidden }),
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
    mutationFn: (payload: ProductMutationPayload) => inventoryService.createProduct(payload),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['inventory'] });
    },
  });
}

export function useUpdateProduct() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, payload }: { id: number; payload: ProductMutationPayload }) =>
      inventoryService.updateProduct(id, payload),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['inventory'] });
    },
  });
}

export function useToggleProductVisibility() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, visible }: { id: number; visible: boolean }) =>
      inventoryService.setVisibility(id, visible),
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
    onSuccess: (_, variables) => {
      if (!variables.preview_only) {
        queryClient.invalidateQueries({ queryKey: ['inventory'] });
      }
    },
  });
}

export function computeClientPreviewPrice(
  costo: number,
  margen: number,
  direction: 'ARRIBA' | 'ABAJO' | 'MAS_CERCANO' | 'NINGUNO',
  unit: 'DECENA' | 'CINCUENTENA' | 'CENTENA'
): number {
  const raw = costo * (1 + margen / 100);
  if (direction === 'NINGUNO') {
    return Math.round(raw * 100) / 100;
  }
  const step = unit === 'DECENA' ? 10 : unit === 'CINCUENTENA' ? 50 : 100;
  if (direction === 'ARRIBA') return Math.ceil(raw / step) * step;
  if (direction === 'ABAJO') return Math.floor(raw / step) * step;
  return Math.round(raw / step) * step;
}
