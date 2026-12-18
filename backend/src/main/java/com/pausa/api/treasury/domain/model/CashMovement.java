package com.pausa.api.treasury.domain.model;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Movimiento de efectivo manual o rápido (tabla caja_movimientos).
 */
public record CashMovement(
        Long id,
        Long cajaSesionId,
        Long userId,
        Long tipoMovimientoConfigId,
        String destino,
        boolean esIngreso,
        BigDecimal monto,
        String descripcion,
        String referenciaExterna,
        String comprobanteUrl,
        Instant fechaMovimiento
) {
}
