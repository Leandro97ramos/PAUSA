package com.pausa.api.reports.domain.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * Modelo puro de lectura para Valorización Actual de Stock y Alertas de Inventario (Módulo 01.6).
 */
public record StockValuationReport(
        BigDecimal capitalACosto,
        BigDecimal valorVentaLista1,
        BigDecimal gananciaPotencialStock,
        long totalProductosActivos,
        long productosStockBajo,
        long productosSinStock,
        long productosStockNegativo,
        long productosCriticosTotal,
        List<CriticalStockItem> topStockCritico
) {

    public record CriticalStockItem(
            Long productoId,
            String codigoBarras,
            String nombre,
            BigDecimal stockActual,
            BigDecimal stockMinimo,
            BigDecimal stockIdeal,
            BigDecimal precioCosto
    ) {
    }
}
