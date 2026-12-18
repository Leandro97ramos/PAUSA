package com.pausa.api.sales.domain.model;

import java.math.BigDecimal;
import java.time.Instant;

public record QuickSaleImputation(
        Long id,
        Long ventaRapidaId,
        Long productoId,
        String productoNombre,
        BigDecimal cantidad,
        BigDecimal montoImputado,
        BigDecimal costoUnitarioHistorico,
        Instant createdAt
) {
}
