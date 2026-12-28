export interface EmployeeOption {
  id: number;
  nombre: string;
  rol_operativo: 'CAJERO' | 'ENCARGADO' | 'ADMIN' | string;
  visible: boolean;
  tiene_pin_rapido: boolean;
}

export interface CurrentShiftResponse {
  activo: boolean;
  turno_id: number | null;
  jornada_id?: number | null;
  turno_anterior_id?: number | null;
  saldo_heredado?: number | null;
  estado: 'ABIERTO' | 'CERRADO' | 'SIN_TURNO';
  user_id: number | null;
  empleado_id?: number | null;
  empleado_nombre?: string | null;
  usuario: string | null;
  tipo_turno_config_id: number | null;
  tipo_turno: string | null;
  fecha_apertura: string | null;
  horas_transcurridas: string;
  caja_sesion_id: number | null;
  saldo_inicial: number;
  observaciones: string | null;
}

export interface JornadaInfo {
  id: number;
  estado: 'ABIERTA' | 'CERRADA';
  abierta_por_user_id: number;
  cerrada_por_user_id: number | null;
  abierta_por_empleado_id?: number | null;
  cerrada_por_empleado_id?: number | null;
  fecha_apertura: string;
  fecha_cierre: string | null;
  fondo_inicial: number;
  saldo_final_consolidado: number | null;
  observaciones: string | null;
}

export interface CurrentDayResponse {
  abierta: boolean;
  jornada: JornadaInfo | null;
  turno_activo: CurrentShiftResponse;
  ultimo_saldo_cierre: number;
}

export interface StartDayPayload {
  tipo_turno_config_id: number;
  empleado_id?: number;
  pin_rapido?: string;
  fondo_inicial: number;
  observaciones?: string;
}

export interface HandoverPayload {
  saldo_final_real?: number | null;
  detalle_billetes?: Record<string, number> | null;
  observaciones_cierre?: string;
  tipo_turno_config_id: number;
  empleado_entrante_id: number;
  pin_rapido?: string;
  migrar_caja: boolean;
  saldo_inicial_entrante?: number | null;
}

export interface HandoverResponse {
  turno_saliente_id: number;
  saldo_final_teorico_saliente: number;
  saldo_final_real_saliente: number;
  diferencia_saliente: number;
  estado_caja_saliente: string;
  turno_entrante: CurrentShiftResponse;
  advertencias: string[];
  pendientes_articulos_rapidos: number;
  pendientes_retiros_sync: number;
}

export interface EndDayPayload {
  saldo_final_real?: number | null;
  detalle_billetes?: Record<string, number> | null;
  observaciones?: string;
}

export interface PaymentMethodTotal {
  codigo: string;
  nombre: string;
  total: number;
}

export interface JornadaSummaryResponse {
  jornada: JornadaInfo;
  abierta_por_nombre: string;
  cerrada_por_nombre: string | null;
  turnos: ShiftHistoryItem[];
  ventas_por_medio_pago: PaymentMethodTotal[];
  total_ingresos_caja: number;
  total_egresos_caja: number;
  total_retiros_caja_fuerte: number;
  diferencia_acumulada: number;
  advertencias: string[];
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
  jornada_id?: number | null;
  turno_anterior_id?: number | null;
  saldo_heredado?: number | null;
  user_id: number;
  empleado_id?: number | null;
  empleado_nombre?: string | null;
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

export interface BusinessDaysFilterParams {
  jornadaId?: number;
  turnoId?: number;
  estado?: 'TODAS' | 'ABIERTA' | 'CERRADA';
  empleadoId?: number;
  desde?: string;
  hasta?: string;
  soloConDiferencia?: boolean;
}
