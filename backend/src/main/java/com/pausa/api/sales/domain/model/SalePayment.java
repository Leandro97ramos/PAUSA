package com.pausa.api.sales.domain.model;

import java.math.BigDecimal;

public record SalePayment(
        Long id,
        Long ventaId,
        Long metodoPagoConfigId,
        String metodoPagoCode,
        String metodoPagoNombre,
        BigDecimal monto
) {
}
