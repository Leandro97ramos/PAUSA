package com.pausa.api.inventory.domain.model;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Registro inmutable de auditoría de cambios de costo o Lista 1 (tabla historico_precios).
 */
public record PriceHistoryEntry(
        Long id,
        Long productoId,
        Long userId,
        BigDecimal precioCostoAnterior,
        BigDecimal precioCostoNuevo,
        BigDecimal precioLista1Anterior,
        BigDecimal precioLista1Nuevo,
        String motivo,
        Instant fechaCambio
) {
}
