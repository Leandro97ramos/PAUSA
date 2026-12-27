import { apiGet, apiPatch, apiPost, apiPostFormData, apiPut } from '../../../shared/services/apiClient';
import type {
  BulkPriceUpdatePayload,
  BulkPriceUpdateResult,
  CreateProductPayload,
  CsvImportResponse,
  PagedProductsResponse,
  PriceHistoryItem,
  ProductItem,
  RestockProductsPayload,
  RestockProductsResponse,
  UpdateProductPayload,
} from '../types/inventory.types';

export const inventoryService = {
  listProducts: (params: {
    q?: string;
    categoriaId?: number;
    marcaId?: number;
    soloStockCritico?: boolean;
    includeHidden?: boolean;
    page?: number;
    size?: number;
  }) => {
    const search = new URLSearchParams();
    if (params.q) search.set('q', params.q);
    if (params.categoriaId !== undefined) search.set('categoriaId', String(params.categoriaId));
    if (params.marcaId !== undefined) search.set('marcaId', String(params.marcaId));
    if (params.soloStockCritico) search.set('soloStockCritico', 'true');
    if (params.includeHidden) search.set('includeHidden', 'true');
    if (params.page !== undefined) search.set('page', String(params.page));
    if (params.size !== undefined) search.set('size', String(params.size));
    const qs = search.toString();
    return apiGet<PagedProductsResponse>(qs ? `/api/v1/products?${qs}` : '/api/v1/products');
  },

  getProduct: (id: number) => apiGet<ProductItem>(`/api/v1/products/${id}`),

  getPriceHistory: (id: number) =>
    apiGet<PriceHistoryItem[]>(`/api/v1/products/${id}/historico-precios`),

  createProduct: (payload: CreateProductPayload) =>
    apiPost<ProductItem>('/api/v1/products', payload),

  updateProduct: (id: number, payload: UpdateProductPayload) =>
    apiPut<ProductItem>(`/api/v1/products/${id}`, payload),

  deactivateProduct: (id: number) =>
    apiPatch<ProductItem>(`/api/v1/products/${id}/deactivate`),

  reactivateProduct: (id: number) =>
    apiPatch<ProductItem>(`/api/v1/products/${id}/reactivate`),

  bulkPriceUpdate: (payload: BulkPriceUpdatePayload) =>
    apiPost<BulkPriceUpdateResult>('/api/v1/products/precios/masivo', payload),

  importCsv: (file: File) => {
    const formData = new FormData();
    formData.append('file', file);
    return apiPostFormData<CsvImportResponse>('/api/v1/products/importar-csv', formData);
  },

  restockProducts: (payload: RestockProductsPayload) =>
    apiPost<RestockProductsResponse>('/api/v1/products/ingreso-stock', payload),
};
