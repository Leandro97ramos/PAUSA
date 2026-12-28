export interface CashMovementItem {
  id: number;
  caja_sesion_id: number;
  user_id: number;
  es_ingreso: boolean;
  monto: number;
  destino: string;
  descripcion: string;
  tipo_movimiento_config_id: number | null;
  tipo_movimiento_nombre: string | null;
  referencia_externa: string | null;
  comprobante_url: string | null;
  fecha_movimiento: string;
}

export interface CashDashboardResponse {
  caja_sesion_id: number;
  turno_id: number;
  estado: 'ABIERTA' | 'CERRADA' | 'DESCUADRADA';
  fecha_apertura: string;
  saldo_inicial: number;
  ventas_efectivo: number;
  ventas_transferencia: number;
  abonos_fiados_efectivo: number;
  abonos_fiados_transferencia: number;
  retiros_caja_fuerte: number;
  ganado_turno: number;
  ingresos_manuales: number;
  egresos_manuales: number;
  total_ingresos: number;
  total_egresos: number;
  efectivo_teorico: number;
  movimientos: CashMovementItem[];
}

export interface RegisterMovementPayload {
  es_ingreso: boolean;
  monto: number;
  descripcion: string;
  destino: string;
  tipo_movimiento_config_id?: number | null;
  referencia_externa?: string;
  comprobante_url?: string | null;
  confirmar_sin_saldo?: boolean;
}

export type SafeBoxSyncStatus = 'PENDIENTE_SYNC' | 'SINCRONIZADO' | 'ERROR';

export interface SafeBoxWithdrawalItem {
  retiro_id: number;
  caja_sesion_id: number;
  user_id: number;
  monto: number;
  fecha_retiro: string;
  observaciones: string | null;
  sync_status: SafeBoxSyncStatus;
  sync_intentos: number;
  fecha_sincronizacion: string | null;
  mensaje: string | null;
}

export interface SafeBoxListResponse {
  total_acumulado: number;
  pendientes_sync: number;
  errores_sync: number;
  google_sheets_configurado: boolean;
  retiros: SafeBoxWithdrawalItem[];
}

export interface RegisterSafeBoxWithdrawalPayload {
  monto: number;
  observaciones?: string;
  confirmar_sin_saldo?: boolean;
}

export interface SyncBatchResponse {
  procesados: number;
  sincronizados: number;
  pendientes: number;
  con_error: number;
  google_sheets_configurado: boolean;
  mensaje: string;
}

export type CashMovementOrigin = 'CAJA_MOVIMIENTO' | 'RETIRO_CAJA_FUERTE';
export type CashMovementType = 'INGRESO' | 'EGRESO' | 'RETIRO_CAJA_FUERTE';

export interface CashMovementHistoryItem {
  id: number;
  origen: CashMovementOrigin;
  tipo: CashMovementType;
  caja_sesion_id: number;
  turno_id: number;
  jornada_id: number | null;
  user_id: number;
  empleado_id: number | null;
  empleado_nombre: string | null;
  es_ingreso: boolean;
  monto: number;
  destino: string | null;
  descripcion: string;
  tipo_movimiento_config_id: number | null;
  tipo_movimiento_nombre: string | null;
  referencia_externa: string | null;
  sync_status: SafeBoxSyncStatus | null;
  fecha_movimiento: string;
}

export interface PagedCashMovementsResponse {
  items: CashMovementHistoryItem[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  total_ingresos: number;
  total_egresos: number;
  total_retiros_caja_fuerte: number;
  saldo_neto: number;
}

export interface CashMovementsFilterParams {
  turnoId?: number;
  jornadaId?: number;
  desde?: string;
  hasta?: string;
  tipo?: 'TODOS' | 'INGRESO' | 'EGRESO' | 'RETIRO_CAJA_FUERTE';
  incluirRetiros?: boolean;
  destino?: string;
  tipoMovimientoConfigId?: number;
  empleadoId?: number;
  q?: string;
  page?: number;
  size?: number;
}
