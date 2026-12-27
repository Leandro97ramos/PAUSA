import { apiGet, apiPost } from '../../../shared/services/apiClient';
import type {
  CloseShiftPayload,
  CloseShiftResponse,
  CurrentDayResponse,
  CurrentShiftResponse,
  EmployeeOption,
  EndDayPayload,
  HandoverPayload,
  HandoverResponse,
  JornadaSummaryResponse,
  OpenShiftPayload,
  PagedShiftHistoryResponse,
  StartDayPayload,
} from '../types/shifts.types';

export const shiftsService = {
  listEmployees: () => apiGet<EmployeeOption[]>('/api/v1/empleados'),

  getCurrent: () => apiGet<CurrentShiftResponse>('/api/v1/turnos/actual'),

  getCurrentDay: () => apiGet<CurrentDayResponse>('/api/v1/jornadas/actual'),

  startDay: (payload: StartDayPayload) =>
    apiPost<CurrentDayResponse>('/api/v1/jornadas/iniciar', payload),

  handover: (payload: HandoverPayload) =>
    apiPost<HandoverResponse>('/api/v1/turnos/relevo', payload),

  endDay: (payload: EndDayPayload) =>
    apiPost<JornadaSummaryResponse>('/api/v1/jornadas/terminar', payload),

  listBusinessDays: () => apiGet<JornadaSummaryResponse[]>('/api/v1/jornadas'),

  getBusinessDaySummary: (id: number) =>
    apiGet<JornadaSummaryResponse>(`/api/v1/jornadas/${id}/resumen`),

  openShift: (payload: OpenShiftPayload) =>
    apiPost<CurrentShiftResponse>('/api/v1/turnos/abrir', payload),

  closeShift: (payload: CloseShiftPayload) =>
    apiPost<CloseShiftResponse>('/api/v1/turnos/cerrar', payload),

  getHistory: (page = 0, size = 20) =>
    apiGet<PagedShiftHistoryResponse>(`/api/v1/turnos/historial?page=${page}&size=${size}`),
};
