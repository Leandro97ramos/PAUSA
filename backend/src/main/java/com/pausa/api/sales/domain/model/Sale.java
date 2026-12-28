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
        List<SalePayment> pagos,
        Long empleadoId,
        String empleadoNombre,
        String clienteNombre,
        Long jornadaId
) {
    public Sale(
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
        this(id, companyId, turnoId, userId, clienteId, nroComprobante, total, estado, fecha, items, pagos, null, null, null, null);
    }

    public enum SaleStatus {
        CONFIRMADA,
        ANULADA,
        DEVUELTA_PARCIAL
    }
}
