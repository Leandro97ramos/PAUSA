package com.pausa.api.treasury.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

/**
 * Sesión financiera 1:1 con un turno (tabla caja_sesiones).
 */
public record CashSession(
        Long id,
        Long companyId,
        Long turnoId,
        Long userId,
        Instant fechaApertura,
        BigDecimal saldoInicial,
        Instant fechaCierre,
        BigDecimal saldoFinalTeorico,
        BigDecimal saldoFinalReal,
        BigDecimal diferencia,
        Map<String, Integer> detalleBilletes,
        CashSessionStatus estado
) {
    public enum CashSessionStatus {
        ABIERTA,
        CERRADA,
        DESCUADRADA
    }
}
