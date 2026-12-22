import { apiGet, apiPost } from '../../../shared/services/apiClient';
import type {
  CashDashboardResponse,
  CashMovementItem,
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
