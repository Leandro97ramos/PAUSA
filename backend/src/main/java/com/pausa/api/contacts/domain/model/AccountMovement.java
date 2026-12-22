package com.pausa.api.contacts.domain.model;

import java.math.BigDecimal;
import java.time.Instant;

public record AccountMovement(
        Long id,
        Long clienteId,
        Long ventaId,
        Long cajaSesionId,
        Long metodoPagoConfigId,
        String metodoPagoCodigo,
        String metodoPagoNombre,
        Long userId,
        MovementType tipoMovimiento,
        BigDecimal monto,
        String descripcion,
        Instant fecha
) {
    public enum MovementType {
        CARGO,
        ABONO
    }
}
