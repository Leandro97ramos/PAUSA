package com.pausa.api.sales.domain.model;

import java.math.BigDecimal;

public record SaleReturnItem(
        Long id,
        Long devolucionId,
        Long detalleVentaId,
        Long productoId,
        BigDecimal cantidad,
        BigDecimal montoReintegro
) {
}
