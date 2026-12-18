package com.pausa.api.sales.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record SaleReturn(
        Long id,
        Long ventaId,
        Long turnoId,
        Long userId,
        Long motivoDevolucionConfigId,
        String motivoNombre,
        Long metodoReintegroConfigId,
        String metodoReintegroCode,
        String metodoReintegroNombre,
        boolean reintegroStock,
        BigDecimal montoDevuelto,
        String observaciones,
        Instant fecha,
        List<SaleReturnItem> items
) {
}
