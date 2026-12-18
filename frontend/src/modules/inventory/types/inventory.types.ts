export type StockStatus = 'NORMAL' | 'CRITICO' | 'SIN_STOCK';
export type RoundingDirection = 'ARRIBA' | 'ABAJO' | 'MAS_CERCANO' | 'NINGUNO';
export type RoundingUnit = 'DECENA' | 'CINCUENTENA' | 'CENTENA';

export interface PriceListItem {
  id?: number;
  nro_lista: number;
  margen_utilidad: number;
  precio_final?: number;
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
  iva_config_id: number | null;
  proveedor_id: number | null;
  precio_costo: number;
  precio_lista_1: number;
  stock_actual: number;
  stock_minimo: number;
  stock_ideal: number;
  ubicacion: string | null;
  stock_status: StockStatus;
  visible: boolean;
  version: number;
  precio_actualizado_at: string;
  dias_desde_ultimo_cambio: number;
  ultima_venta_at: string | null;
  dias_desde_ultima_venta: number | null;
  listas_precios: PriceListItem[];
}

export interface InventoryOverviewResponse {
  items: ProductItem[];
  valorizacion_total_stock: number;
  cantidad_criticos: number;
  cantidad_sin_stock: number;
}

export interface ProductMutationPayload {
  version?: number;
  motivo_cambio?: string;
  identidad: {
    codigo_barras: string;
    nombre: string;
    descripcion?: string;
    marca_config_id: number;
    categoria_config_id: number;
    unidad_config_id: number;
    imagen_url?: string;
  };
  finanzas: {
    precio_costo: number;
    iva_config_id?: number | null;
    redondeo: {
      direccion: RoundingDirection;
      unidad?: RoundingUnit;
    };
    listas_precios: PriceListItem[];
  };
  logistica: {
    stock_actual: number;
    stock_minimo: number;
    stock_ideal: number;
    ubicacion?: string;
    proveedor_id?: number | null;
  };
}

export interface PriceHistoryItem {
  id: number;
  productoId: number;
  userId: number;
  precioCostoAnterior: number;
  precioCostoNuevo: number;
  precioLista1Anterior: number | null;
  precioLista1Nuevo: number | null;
  motivo: string | null;
  fechaCambio: string;
}

export interface BulkPriceUpdatePayload {
  product_ids: number[];
  percentage_increase: number;
  direccion: RoundingDirection;
  unidad?: RoundingUnit;
  motivo?: string;
  preview_only: boolean;
}

export interface BulkPricePreviewItem {
  productId: number;
  codigoBarras: string;
  nombre: string;
  costoAnterior: number;
  costoNuevo: number;
  lista1Anterior: number;
  lista1Nuevo: number;
}
