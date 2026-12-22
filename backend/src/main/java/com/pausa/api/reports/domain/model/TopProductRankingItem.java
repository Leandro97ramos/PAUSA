package com.pausa.api.reports.domain.model;

import java.math.BigDecimal;

/**
 * Modelo puro de lectura para Ranking de Productos Más Vendidos y su Rentabilidad Real O(1) (Módulo 01.6).
 */
public record TopProductRankingItem(
        Long productoId,
        String codigoBarras,
        String nombre,
        String categoriaNombre,
        BigDecimal unidadesVendidas,
        BigDecimal ingresosNetos,
        BigDecimal costoHistoricoTotal,
        BigDecimal gananciaBruta,
        BigDecimal margenPorcentaje
) {
}
