package com.pausa.api.sales.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record QuickSalePending(
        Long id,
        Long detalleVentaId,
        Long ventaId,
        Long companyId,
        Instant fechaVenta,
        String descripcionManual,
        BigDecimal montoOriginal,
        BigDecimal saldoPendiente,
        QuickSaleStatus estado,
        Long conciliadoPorUserId,
        Instant conciliadoAt,
        List<QuickSaleImputation> imputaciones,
        List<PaymentMethodSummary> mediosPago
) {
    public QuickSalePending {
        imputaciones = imputaciones != null ? List.copyOf(imputaciones) : List.of();
        mediosPago = mediosPago != null ? List.copyOf(mediosPago) : List.of();
    }

    public QuickSalePending(
            Long id,
            Long detalleVentaId,
            Long ventaId,
            Long companyId,
            Instant fechaVenta,
            String descripcionManual,
            BigDecimal montoOriginal,
            BigDecimal saldoPendiente,
            QuickSaleStatus estado,
            Long conciliadoPorUserId,
            Instant conciliadoAt,
            List<QuickSaleImputation> imputaciones
    ) {
        this(
                id,
                detalleVentaId,
                ventaId,
                companyId,
                fechaVenta,
                descripcionManual,
                montoOriginal,
                saldoPendiente,
                estado,
                conciliadoPorUserId,
                conciliadoAt,
                imputaciones,
                List.of()
        );
    }

    public record PaymentMethodSummary(
            String codigo,
            String metodo,
            BigDecimal monto
    ) {
    }

    public enum QuickSaleStatus {
        EN_ESPERA,
        VENTA_SUELTA,
        CONCILIADA
    }
}
