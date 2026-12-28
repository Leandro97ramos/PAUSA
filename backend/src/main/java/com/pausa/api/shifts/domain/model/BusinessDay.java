package com.pausa.api.shifts.domain.model;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Entidad pura de dominio para jornadas comerciales (tabla jornadas_comerciales).
 * Agrupa uno o más turnos operativos consecutivos (incluso tras cruzar medianoche).
 */
public record BusinessDay(
        Long id,
        Long companyId,
        Long abiertaPorUserId,
        Long cerradaPorUserId,
        Long abiertaPorEmpleadoId,
        Long cerradaPorEmpleadoId,
        Instant fechaApertura,
        Instant fechaCierre,
        BigDecimal fondoInicial,
        BigDecimal saldoFinalConsolidado,
        BusinessDayStatus estado,
        String observaciones
) {
    public enum BusinessDayStatus {
        ABIERTA,
        CERRADA
    }

    public boolean isOpen() {
        return estado == BusinessDayStatus.ABIERTA;
    }
}
