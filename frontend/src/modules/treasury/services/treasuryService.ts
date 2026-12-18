import { apiGet, apiPost } from '../../../shared/services/apiClient';
import type {
  CashDashboardResponse,
  CashMovementItem,
  RegisterMovementPayload,
} from '../types/treasury.types';

export const treasuryService = {
  getCurrentCash: () => apiGet<CashDashboardResponse>('/api/v1/tesoreria/caja-actual'),

  registerMovement: (payload: RegisterMovementPayload) =>
    apiPost<CashMovementItem>('/api/v1/tesoreria/movimientos', payload),

  registerQuickMovement: (payload: RegisterMovementPayload) =>
    apiPost<CashMovementItem>('/api/v1/tesoreria/movimientos/rapido', payload),
};
