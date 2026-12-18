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
