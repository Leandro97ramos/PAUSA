import { apiGet, apiPost } from '../../../shared/services/apiClient';
import type {
  CloseShiftPayload,
  CloseShiftResponse,
  CurrentShiftResponse,
  OpenShiftPayload,
  PagedShiftHistoryResponse,
} from '../types/shifts.types';

export const shiftsService = {
  getCurrent: () => apiGet<CurrentShiftResponse>('/api/v1/turnos/actual'),

  openShift: (payload: OpenShiftPayload) =>
    apiPost<CurrentShiftResponse>('/api/v1/turnos/abrir', payload),

  closeShift: (payload: CloseShiftPayload) =>
    apiPost<CloseShiftResponse>('/api/v1/turnos/cerrar', payload),

  getHistory: (page = 0, size = 20) =>
    apiGet<PagedShiftHistoryResponse>(`/api/v1/turnos/historial?page=${page}&size=${size}`),
};
