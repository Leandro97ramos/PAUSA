import { apiGet, apiPost } from '../../../shared/services/apiClient';
import type {
  CreateReturnPayload,
  CreateSaleConfirmationResponse,
  CreateSalePayload,
  PagedPosProductsResponse,
  PagedSalesResponse,
  QuickSalePendingRecord,
  ReconcileQuickSalePayload,
  ReconcileQuickSaleResponse,
  SaleRecord,
} from '../types/pos.types';

export const posService = {
  searchCatalogProducts: (params: {
    q?: string;
    categoriaId?: number | null;
    marcaId?: number | null;
    page?: number;
    size?: number;
  }) => {
    const qs = new URLSearchParams();
    if (params.q) qs.set('q', params.q);
    if (params.categoriaId) qs.set('categoriaId', String(params.categoriaId));
    if (params.marcaId) qs.set('marcaId', String(params.marcaId));
    qs.set('page', String(params.page ?? 0));
    qs.set('size', String(params.size ?? 10));
    return apiGet<PagedPosProductsResponse>(`/api/v1/products?${qs.toString()}`);
  },

  createSale: (payload: CreateSalePayload) =>
    apiPost<CreateSaleConfirmationResponse>('/api/v1/ventas', payload),

  listSales: (params: { soloTurnoActual?: boolean; estado?: string; page?: number; size?: number }) => {
    const qs = new URLSearchParams();
    qs.set('soloTurnoActual', String(params.soloTurnoActual ?? true));
    if (params.estado) qs.set('estado', params.estado);
    qs.set('page', String(params.page ?? 0));
    qs.set('size', String(params.size ?? 20));
    return apiGet<PagedSalesResponse>(`/api/v1/ventas?${qs.toString()}`);
  },

  getSaleDetail: (saleId: number) => apiGet<SaleRecord>(`/api/v1/ventas/${saleId}`),

  listQuickSales: (estado?: string) => {
    const qs = estado && estado !== 'TODOS' ? `?estado=${encodeURIComponent(estado)}` : '';
    return apiGet<QuickSalePendingRecord[]>(`/api/v1/ventas/rapidas${qs}`);
  },

  reconcileQuickSale: (id: number, payload: ReconcileQuickSalePayload) =>
    apiPost<ReconcileQuickSaleResponse>(`/api/v1/ventas/rapidas/${id}/conciliar`, payload),

  registerReturn: (saleId: number, payload: CreateReturnPayload) =>
    apiPost<SaleRecord>(`/api/v1/ventas/${saleId}/devolucion`, payload),
};
