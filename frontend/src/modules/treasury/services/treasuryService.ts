import { apiGet, apiPost } from '../../../shared/services/apiClient';
import type {
  CashDashboardResponse,
  CashMovementItem,
  CashMovementsFilterParams,
  PagedCashMovementsResponse,
  RegisterMovementPayload,
  RegisterSafeBoxWithdrawalPayload,
  SafeBoxListResponse,
  SafeBoxWithdrawalItem,
  SyncBatchResponse,
} from '../types/treasury.types';

export const treasuryService = {
  getCurrentCash: () => apiGet<CashDashboardResponse>('/api/v1/tesoreria/caja-actual'),

  registerMovement: (payload: RegisterMovementPayload) =>
    apiPost<CashMovementItem>('/api/v1/tesoreria/movimientos', payload),

  registerQuickMovement: (payload: RegisterMovementPayload) =>
    apiPost<CashMovementItem>('/api/v1/tesoreria/movimientos/rapido', payload),

  listMovements: (params: CashMovementsFilterParams = {}) => {
    const qs = new URLSearchParams();
    if (params.turnoId != null) qs.set('turnoId', String(params.turnoId));
    if (params.jornadaId != null) qs.set('jornadaId', String(params.jornadaId));
    if (params.desde) qs.set('desde', params.desde);
    if (params.hasta) qs.set('hasta', params.hasta);
    if (params.tipo && params.tipo !== 'TODOS') qs.set('tipo', params.tipo);
    if (params.incluirRetiros !== undefined) qs.set('incluirRetiros', String(params.incluirRetiros));
    if (params.destino && params.destino.trim()) qs.set('destino', params.destino.trim());
    if (params.tipoMovimientoConfigId != null) {
      qs.set('tipoMovimientoConfigId', String(params.tipoMovimientoConfigId));
    }
    if (params.empleadoId != null) qs.set('empleadoId', String(params.empleadoId));
    if (params.q && params.q.trim()) qs.set('q', params.q.trim());
    qs.set('page', String(params.page ?? 0));
    qs.set('size', String(params.size ?? 20));
    return apiGet<PagedCashMovementsResponse>(`/api/v1/tesoreria/movimientos?${qs.toString()}`);
  },

  // --- Caja Fuerte y Google Sheets (/api/v1/tesoreria/caja-fuerte) ---
  listSafeBoxWithdrawals: (params?: { syncStatus?: string; soloSesionActual?: boolean }) => {
    const qs = new URLSearchParams();
    if (params?.syncStatus && params.syncStatus !== 'TODOS') {
      qs.set('syncStatus', params.syncStatus);
    }
    if (params?.soloSesionActual) {
      qs.set('soloSesionActual', 'true');
    }
    const queryString = qs.toString();
    return apiGet<SafeBoxListResponse>(
      queryString
        ? `/api/v1/tesoreria/caja-fuerte/retiros?${queryString}`
        : '/api/v1/tesoreria/caja-fuerte/retiros'
    );
  },

  registerSafeBoxWithdrawal: (payload: RegisterSafeBoxWithdrawalPayload) =>
    apiPost<SafeBoxWithdrawalItem>('/api/v1/tesoreria/caja-fuerte/retiro', payload),

  retrySafeBoxWithdrawal: (retiroId: number) =>
    apiPost<SafeBoxWithdrawalItem>(
      `/api/v1/tesoreria/caja-fuerte/retiros/${retiroId}/reintentar`,
      {}
    ),

  forceSafeBoxSync: () =>
    apiPost<SyncBatchResponse>('/api/v1/tesoreria/caja-fuerte/sincronizar', {}),
};
