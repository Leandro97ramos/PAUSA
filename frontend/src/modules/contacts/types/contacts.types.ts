export interface CustomerItem {
  id: number;
  company_id: number;
  nombre: string;
  telefono: string | null;
  tipo_cliente_config_id: number | null;
  tipo_cliente_nombre: string | null;
  estado_credito_config_id: number | null;
  estado_credito_codigo: string | null;
  estado_credito_nombre: string | null;
  limite_credito: number;
  saldo_actual: number;
  credito_disponible: number;
  credito_activo: boolean;
  visible: boolean;
  created_at: string;
  updated_at: string;
}

export interface CreateCustomerPayload {
  nombre: string;
  telefono?: string;
  tipo_cliente_config_id?: number | null;
  estado_credito_config_id?: number | null;
  limite_credito: number;
}

export interface UpdateCustomerPayload {
  nombre?: string;
  telefono?: string;
  tipo_cliente_config_id?: number | null;
  estado_credito_config_id?: number | null;
  limite_credito?: number;
  visible?: boolean;
}

export interface AccountMovementItem {
  id: number;
  cliente_id: number;
  venta_id: number | null;
  caja_sesion_id: number | null;
  metodo_pago_config_id: number | null;
  metodo_pago_codigo: string | null;
  metodo_pago_nombre: string | null;
  user_id: number;
  tipo_movimiento: 'CARGO' | 'ABONO';
  monto: number;
  descripcion: string | null;
  fecha: string;
}

export interface RegisterAccountPaymentPayload {
  monto: number;
  metodo_pago_config_id: number;
  descripcion?: string;
}

export interface AccountPaymentResponse {
  cliente: CustomerItem;
  movimiento: AccountMovementItem;
}

export interface SupplierItem {
  id: number;
  company_id: number;
  nombre: string;
  telefono: string | null;
  cuit: string | null;
  email: string | null;
  notas: string | null;
  visible: boolean;
  created_at: string;
}

export interface CreateSupplierPayload {
  nombre: string;
  telefono?: string;
  cuit?: string;
  email?: string;
  notas?: string;
}

export interface UpdateSupplierPayload {
  nombre?: string;
  telefono?: string;
  cuit?: string;
  email?: string;
  notas?: string;
  visible?: boolean;
}
