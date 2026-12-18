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
        List<QuickSaleImputation> imputaciones
) {
    public enum QuickSaleStatus {
        EN_ESPERA,
        VENTA_SUELTA,
        CONCILIADA
    }
}
