export type StockStatus = 'NORMAL' | 'CRITICO' | 'SIN_STOCK';
export type RoundingDirection = 'ARRIBA' | 'ABAJO' | 'CERCANO' | 'NINGUNO';
export type RoundingUnit = 'DECENA' | 'CENTENA' | 'NINGUNA';

export interface PriceListItem {
  id?: number;
  nro_lista: number;
  margen_utilidad?: number | null;
  precio_final?: number | null;
}

export interface ProductItem {
  id: number;
  elemento_id: number;
  company_id: number;
  codigo_barras: string;
  nombre: string;
  descripcion: string | null;
  marca_config_id: number;
  categoria_config_id: number;
  unidad_config_id: number;
  imagen_url: string | null;
  proveedor_id: number | null;
  iva_config_id: number | null;
  precio_costo: number;
  precio_lista_1: number;
  stock_actual: number;
  stock_minimo: number;
  stock_ideal: number;
  stock_critico: boolean;
  ubicacion: string | null;
  visible: boolean;
  version: number;
  precio_actualizado_at: string;
  dias_desde_cambio_precio: number;
  ultima_venta_at: string | null;
  listas_precios: PriceListItem[];
}

export interface PagedProductsResponse {
  items: ProductItem[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface ProductIdentityPayload {
  codigo_barras?: string;
  nombre: string;
  descripcion?: string;
  marca_config_id: number;
  categoria_config_id: number;
  unidad_config_id: number;
  imagen_url?: string;
}

export interface RoundingPayload {
  direccion?: RoundingDirection;
  unidad?: RoundingUnit;
  multiplo?: number;
  codigo?: string;
}

export interface ProductFinancePayload {
  precio_costo: number;
  iva_config_id?: number | null;
  redondeo?: RoundingPayload;
  listas_precios: PriceListItem[];
}

export interface ProductLogisticsPayload {
  stock_actual?: number;
  stock_minimo?: number;
  stock_ideal?: number;
  ubicacion?: string;
  proveedor_id?: number | null;
}

export interface CreateProductPayload {
  identidad: ProductIdentityPayload;
  finanzas: ProductFinancePayload;
  logistica?: ProductLogisticsPayload;
}

export interface UpdateProductPayload {
  version: number;
  identidad: ProductIdentityPayload;
  finanzas: ProductFinancePayload;
  logistica?: ProductLogisticsPayload;
  motivo_cambio_precio?: string;
}

export interface PriceHistoryItem {
  id: number;
  producto_id: number;
  user_id: number;
  precio_costo_anterior: number;
  precio_costo_nuevo: number;
  precio_lista1_anterior: number | null;
  precio_lista1_nuevo: number | null;
  motivo: string | null;
  fecha_cambio: string;
}

export interface BulkPriceUpdatePayload {
  porcentaje: number;
  categoria_config_id?: number | null;
  marca_config_id?: number | null;
  product_ids?: number[];
  redondeo?: RoundingPayload;
  motivo?: string;
}

export interface BulkPriceUpdateResult {
  productosActualizados: number;
}

export interface BulkPricePreviewItem {
  productId: number;
  nombre: string;
  lista1Anterior: number;
  lista1Nuevo: number;
}

export interface CsvRowErrorItem {
  fila: number;
  codigo_barras: string;
  motivo: string;
}

export interface CsvImportResponse {
  total_filas: number;
  importados: number;
  errores: number;
  detalle_errores: CsvRowErrorItem[];
}

export interface RestockItemPayload {
  productoId: number;
  cantidadRecibida: number;
  nuevoPrecioCosto?: number | null;
  actualizarPrecios?: boolean;
}

export interface RestockProductsPayload {
  proveedorId?: number | null;
  observacion?: string;
  items: RestockItemPayload[];
}

export interface RestockProductsResponse {
  productos_actualizados: number;
  total_unidades_ingresadas: number;
  monto_total_estimado: number;
}
