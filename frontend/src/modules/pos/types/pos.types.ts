export interface PosProductPriceList {
  id?: number;
  nro_lista: number;
  margen_utilidad: number;
  precio_final: number;
}

export interface PosCatalogProduct {
  id: number;
  elemento_id: number;
  codigo_barras: string;
  nombre: string;
  descripcion: string | null;
  marca_config_id: number;
  categoria_config_id: number;
  unidad_config_id: number;
  imagen_url: string | null;
  precio_costo: number;
  precio_lista_1: number;
  stock_actual: number;
  stock_minimo: number;
  stock_critico: boolean;
  ubicacion: string | null;
  visible: boolean;
  listas_precios: PosProductPriceList[];
}

export interface PagedPosProductsResponse {
  items: PosCatalogProduct[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface PosCartItem {
  lineKey: string;
  producto_id: number | null;
  codigo_barras?: string;
  nombre: string;
  imagen_url?: string | null;
  es_rapido: boolean;
  nro_lista: number;
  cantidad: number;
  precio_unitario: number;
  descuento: number;
  listas_precios?: PosProductPriceList[];
}

export interface PosTabState {
  id: string;
  label: string;
  nroLista: number;
  clienteIdInput: string;
  nroComprobante: string;
  selectedMetodoPagoId: number | null;
  cashTenderedInput: string;
  items: PosCartItem[];
}

export interface CreateSalePayload {
  cliente_id?: number | null;
  nro_comprobante?: string;
  nro_lista: number;
  items: Array<{
    producto_id?: number | null;
    descripcion?: string;
    es_rapido: boolean;
    nro_lista: number;
    cantidad: number;
    precio_unitario: number;
    descuento: number;
  }>;
  pagos: Array<{
    metodo_pago_config_id: number;
    monto: number;
  }>;
}

export interface SaleItemRecord {
  id: number;
  producto_id: number | null;
  nombre: string;
  es_rapido: boolean;
  nro_lista: number;
  cantidad: number;
  precio_unitario_aplicado: number;
  descuento: number;
  costo_unitario_historico: number;
  subtotal: number;
  cantidad_devuelta: number;
}

export interface SalePaymentRecord {
  id: number;
  metodo_pago_config_id: number;
  metodo_codigo: string;
  metodo_nombre: string;
  monto: number;
}

export interface SaleReturnRecord {
  id: number;
  venta_id: number;
  turno_id: number;
  motivo_devolucion_config_id: number;
  motivo_nombre: string | null;
  metodo_reintegro_config_id: number;
  metodo_reintegro_codigo: string | null;
  metodo_reintegro_nombre: string | null;
  reintegro_stock: boolean;
  monto_devuelto: number;
  observaciones: string | null;
  fecha: string;
}

export interface SaleRecord {
  id: number;
  turno_id: number;
  jornada_id?: number | null;
  user_id: number;
  empleado_id?: number | null;
  empleado_nombre?: string | null;
  cliente_id: number | null;
  cliente_nombre?: string | null;
  nro_comprobante: string | null;
  total: number;
  estado: 'CONFIRMADA' | 'DEVUELTA_PARCIAL' | 'ANULADA';
  fecha: string;
  tiene_f10?: boolean;
  items: SaleItemRecord[];
  pagos: SalePaymentRecord[];
  devoluciones: SaleReturnRecord[];
}

export interface CreateSaleConfirmationResponse {
  venta: SaleRecord;
  vuelto: number;
  alertas_stock: string[];
}

export interface PagedSalesResponse {
  items: SaleRecord[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  totalMonto?: number;
}

export interface SalesHistoryFilterParams {
  soloTurnoActual?: boolean;
  turnoId?: number;
  jornadaId?: number;
  empleadoId?: number;
  metodoPagoId?: number;
  estado?: string;
  q?: string;
  conDevolucion?: boolean;
  conF10?: boolean;
  desde?: string;
  hasta?: string;
  page?: number;
  size?: number;
}

export interface QuickSaleImputationRecord {
  id: number;
  producto_id: number;
  producto_nombre: string;
  cantidad: number;
  monto_imputado: number;
  costo_unitario_historico: number;
  created_at: string;
}

export interface QuickSalePaymentMethodRecord {
  codigo: string;
  metodo: string;
  monto: number;
}

export interface QuickSalePendingRecord {
  id: number;
  detalle_venta_id: number;
  venta_id: number;
  fecha_venta: string;
  descripcion_manual: string;
  monto_original: number;
  saldo_pendiente: number;
  estado: 'EN_ESPERA' | 'VENTA_SUELTA' | 'CONCILIADA';
  conciliado_por_user_id: number | null;
  conciliado_at: string | null;
  imputaciones: QuickSaleImputationRecord[];
  medios_pago?: QuickSalePaymentMethodRecord[];
}

export interface ReconcileQuickSalePayload {
  accion: 'VENTA_SUELTA' | 'VINCULAR_PRODUCTOS';
  imputaciones?: Array<{
    producto_id: number;
    cantidad: number;
    monto_imputado: number;
  }>;
}

export interface ReconcileQuickSaleResponse {
  venta_rapida: QuickSalePendingRecord;
  alertas_stock: string[];
}

export interface CreateReturnPayload {
  motivo_devolucion_config_id: number;
  metodo_reintegro_config_id: number;
  reintegrar_stock: boolean;
  observaciones?: string;
  cliente_id?: number | null;
  items_devueltos: Array<{
    detalle_venta_id: number;
    cantidad: number;
    monto_reintegro: number;
  }>;
}
