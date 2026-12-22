package com.pausa.api.contacts.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

/**
 * Entidad pura de dominio para Cliente y su estado de Cuenta Corriente / Fiado (Módulo 01.5).
 * RN-FIA-01 / RN-POS-04: saldoActual positivo representa deuda acumulada del cliente.
 */
public record Customer(
        Long id,
        Long companyId,
        String nombre,
        String telefono,
        Long tipoClienteConfigId,
        String tipoClienteNombre,
        Long estadoCreditoConfigId,
        String estadoCreditoCodigo,
        String estadoCreditoNombre,
        BigDecimal limiteCredito,
        BigDecimal saldoActual,
        boolean visible,
        Instant createdAt,
        Instant updatedAt
) {

    public boolean isCreditActive() {
        return visible && "ACTIVO".equalsIgnoreCase(estadoCreditoCodigo);
    }

    public BigDecimal creditoDisponible() {
        BigDecimal lim = limiteCredito != null ? limiteCredito : BigDecimal.ZERO;
        BigDecimal sal = saldoActual != null ? saldoActual : BigDecimal.ZERO;
        BigDecimal diff = lim.subtract(sal);
        return (diff.compareTo(BigDecimal.ZERO) > 0 ? diff : BigDecimal.ZERO)
                .setScale(4, RoundingMode.HALF_UP);
    }

    public boolean hasAvailableCredit(BigDecimal amount) {
        if (!isCreditActive() || amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return false;
        }
        BigDecimal lim = limiteCredito != null ? limiteCredito : BigDecimal.ZERO;
        BigDecimal sal = saldoActual != null ? saldoActual : BigDecimal.ZERO;
        return sal.add(amount).compareTo(lim) <= 0;
    }
}
