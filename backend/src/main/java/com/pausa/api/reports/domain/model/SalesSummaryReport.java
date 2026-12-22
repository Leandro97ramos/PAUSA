package com.pausa.api.reports.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Modelo puro de lectura para Resumen de Ventas, Ganancia Bruta O(1) y Medios de Pago (Módulo 01.6 — RN-REP-01).
 */
public record SalesSummaryReport(
        Instant desde,
        Instant hasta,
        Long turnoId,
        Long userId,
        SalesKpis kpis,
        List<DailySalesPoint> serieDiaria,
        List<PaymentMethodBreakdown> mediosPago
) {

    public record SalesKpis(
            BigDecimal totalVentasNetas,
            BigDecimal costoMercaderia,
            BigDecimal gananciaBruta,
            BigDecimal margenPromedioPorcentaje,
            BigDecimal ticketPromedio,
            long cantidadOperaciones
    ) {
    }

    public record DailySalesPoint(
            LocalDate fecha,
            BigDecimal ventasNetas,
            BigDecimal costoMercaderia,
            BigDecimal gananciaBruta,
            long cantidadOperaciones
    ) {
    }

    public record PaymentMethodBreakdown(
            Long metodoPagoConfigId,
            String codigo,
            String nombre,
            BigDecimal totalRecaudado,
            long cantidadOperaciones,
            BigDecimal porcentaje
    ) {
    }
}
