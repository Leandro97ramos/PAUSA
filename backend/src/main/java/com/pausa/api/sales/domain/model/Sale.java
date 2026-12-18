package com.pausa.api.sales.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record Sale(
        Long id,
        Long companyId,
        Long turnoId,
        Long userId,
        Long clienteId,
        String nroComprobante,
        BigDecimal total,
        SaleStatus estado,
        Instant fecha,
        List<SaleItem> items,
        List<SalePayment> pagos
) {
    public enum SaleStatus {
        CONFIRMADA,
        ANULADA,
        DEVUELTA_PARCIAL
    }
}
