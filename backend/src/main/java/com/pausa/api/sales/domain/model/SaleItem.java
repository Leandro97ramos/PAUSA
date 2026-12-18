package com.pausa.api.sales.domain.model;

import java.math.BigDecimal;

public record SaleItem(
        Long id,
        Long ventaId,
        Long productoId,
        String productoNombre,
        String descripcionManual,
        boolean esRapido,
        int nroLista,
        BigDecimal cantidad,
        BigDecimal precioUnitarioAplicado,
        BigDecimal descuento,
        BigDecimal costoUnitarioHistorico,
        BigDecimal subtotal
) {
}
