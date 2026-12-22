export interface SalesKpisDto {
  total_ventas_netas: number;
  costo_mercaderia: number;
  ganancia_bruta: number;
  margen_promedio_porcentaje: number;
  ticket_promedio: number;
  cantidad_operaciones: number;
}

export interface DailySalesPointDto {
  fecha: string;
  ventas_netas: number;
  costo_mercaderia: number;
  ganancia_bruta: number;
  cantidad_operaciones: number;
}

export interface PaymentMethodBreakdownDto {
  metodo_pago_config_id: number;
  codigo: string;
  nombre: string;
  total_recaudado: number;
  cantidad_operaciones: number;
  porcentaje: number;
}

export interface SalesSummaryResponse {
  desde: string;
  hasta: string;
  turno_id: number | null;
  user_id: number | null;
  kpis: SalesKpisDto;
  serie_diaria: DailySalesPointDto[];
  medios_pago: PaymentMethodBreakdownDto[];
}

export interface CriticalStockItemDto {
  producto_id: number;
  codigo_barras: string;
  nombre: string;
  stock_actual: number;
  stock_minimo: number;
  stock_ideal: number;
  precio_costo: number;
}

export interface StockValuationResponse {
  capital_a_costo: number;
  valor_venta_lista_1: number;
  ganancia_potencial_stock: number;
  total_productos_activos: number;
  productos_stock_bajo: number;
  productos_sin_stock: number;
  productos_stock_negativo: number;
  productos_criticos_total: number;
  top_stock_critico: CriticalStockItemDto[];
}

export interface TopProductRankingDto {
  producto_id: number;
  codigo_barras: string;
  nombre: string;
  categoria_nombre: string;
  unidades_vendidas: number;
  ingresos_netos: number;
  costo_historico_total: number;
  ganancia_bruta: number;
  margen_porcentaje: number;
}

export interface ReportsFilterParams {
  desde?: string;
  hasta?: string;
  turnoId?: number | null;
  userId?: number | null;
  limite?: number;
}
