package com.pausa.api.shifts.domain.port.out;

import java.math.BigDecimal;
import java.util.List;

/**
 * Puerto de solo lectura para consolidar métricas de una jornada comercial
 * (ventas por medio de pago, movimientos de caja, retiros y alertas RN-TUR-05).
 */
public interface JornadaConsolidationPort {

    record PaymentMethodTotal(
            String codigo,
            String nombre,
            BigDecimal total
    ) {
    }

    record JornadaMetrics(
            List<PaymentMethodTotal> ventasPorMedioPago,
            BigDecimal totalIngresosCaja,
            BigDecimal totalEgresosCaja,
            BigDecimal totalRetirosCajaFuerte,
            long pendientesArticulosRapidos,
            long pendientesRetirosSync
    ) {
    }

    JornadaMetrics calculateMetrics(Long companyId, List<Long> turnoIds);

    long countPendingQuickSales(Long companyId);

    long countPendingSafeBoxSyncs(Long companyId);
}
