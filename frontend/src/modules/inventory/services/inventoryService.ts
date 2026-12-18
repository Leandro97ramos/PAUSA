import { apiGet, apiPatch, apiPost, apiPut } from '../../../shared/services/apiClient';
import type {
  BulkPricePreviewItem,
  BulkPriceUpdatePayload,
  InventoryOverviewResponse,
  PriceHistoryItem,
  ProductItem,
  ProductMutationPayload,
} from '../types/inventory.types';

export const inventoryService = {
  listProducts: (params: { q?: string; criticalOnly?: boolean; includeHidden?: boolean }) => {
    const search = new URLSearchParams();
    if (params.q) search.set('q', params.q);
    if (params.criticalOnly) search.set('criticalOnly', 'true');
    if (params.includeHidden) search.set('includeHidden', 'true');
    return apiGet<InventoryOverviewResponse>(`/api/v1/products?${search.toString()}`);
  },

  getProduct: (id: number) => apiGet<ProductItem>(`/api/v1/products/${id}`),

  getPriceHistory: (id: number) =>
    apiGet<PriceHistoryItem[]>(`/api/v1/products/${id}/price-history`),

  createProduct: (payload: ProductMutationPayload) =>
    apiPost<ProductItem>('/api/v1/products', payload),

  updateProduct: (id: number, payload: ProductMutationPayload) =>
    apiPut<ProductItem>(`/api/v1/products/${id}`, payload),

  setVisibility: (id: number, visible: boolean) =>
    apiPatch<ProductItem>(`/api/v1/products/${id}/visibility`, { visible }),

  bulkPriceUpdate: (payload: BulkPriceUpdatePayload) =>
    apiPost<BulkPricePreviewItem[]>('/api/v1/products/bulk-price-update', payload),
};
