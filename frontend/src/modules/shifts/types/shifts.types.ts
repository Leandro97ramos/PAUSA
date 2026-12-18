export interface CurrentShiftResponse {
  activo: boolean;
  turno_id: number | null;
  estado: 'ABIERTO' | 'CERRADO' | 'SIN_TURNO';
  user_id: number | null;
  usuario: string | null;
  tipo_turno_config_id: number | null;
  tipo_turno: string | null;
  fecha_apertura: string | null;
  horas_transcurridas: string;
  caja_sesion_id: number | null;
  saldo_inicial: number;
  observaciones: string | null;
}

export interface OpenShiftPayload {
  tipo_turno_config_id: number;
  fondo_caja_inicial: number;
  observaciones?: string;
}

export interface CloseShiftPayload {
  saldo_final_real?: number | null;
  detalle_billetes?: Record<string, number> | null;
  observaciones?: string;
}

export interface CloseShiftResponse {
  turno_id: number;
  estado_turno: string;
  fecha_cierre: string;
  caja_sesion_id: number;
  estado_caja: 'CERRADA' | 'DESCUADRADA' | string;
  saldo_inicial: number;
  saldo_final_teorico: number;
  saldo_final_real: number;
  diferencia: number;
  advertencias: string[];
}

export interface ShiftHistoryItem {
  turno_id: number;
  user_id: number;
  usuario: string;
  tipo_turno: string;
  estado_turno: string;
  fecha_apertura: string;
  fecha_cierre: string | null;
  duracion_horas: string;
  observaciones: string | null;
  caja_sesion_id: number | null;
  estado_caja: 'ABIERTA' | 'CERRADA' | 'DESCUADRADA' | null;
  saldo_inicial: number | null;
  saldo_final_teorico: number | null;
  saldo_final_real: number | null;
  diferencia: number | null;
}

export interface PagedShiftHistoryResponse {
  items: ShiftHistoryItem[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}
