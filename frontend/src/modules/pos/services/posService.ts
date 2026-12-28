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
  SalesHistoryFilterParams,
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

  listSales: (params: SalesHistoryFilterParams) => {
    const qs = new URLSearchParams();
    if (params.soloTurnoActual !== undefined) {
      qs.set('soloTurnoActual', String(params.soloTurnoActual));
    }
    if (params.turnoId != null) qs.set('turnoId', String(params.turnoId));
    if (params.jornadaId != null) qs.set('jornadaId', String(params.jornadaId));
    if (params.empleadoId != null) qs.set('empleadoId', String(params.empleadoId));
    if (params.metodoPagoId != null) qs.set('metodoPagoId', String(params.metodoPagoId));
    if (params.estado && params.estado !== 'TODOS') qs.set('estado', params.estado);
    if (params.q && params.q.trim()) qs.set('q', params.q.trim());
    if (params.conDevolucion) qs.set('conDevolucion', 'true');
    if (params.conF10) qs.set('conF10', 'true');
    if (params.desde) qs.set('desde', params.desde);
    if (params.hasta) qs.set('hasta', params.hasta);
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
