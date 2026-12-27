package com.pausa.api.shifts.domain.model;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;

/**
 * Entidad pura de dominio para turnos operativos del local (tabla turnos).
 */
public record Shift(
        Long id,
        Long companyId,
        Long userId,
        Long empleadoId,
        Long tipoTurnoConfigId,
        Long jornadaId,
        Long turnoAnteriorId,
        BigDecimal saldoHeredado,
        Instant fechaApertura,
        Instant fechaCierre,
        ShiftStatus estado,
        String observaciones
) {
    public Shift(
            Long id,
            Long companyId,
            Long userId,
            Long tipoTurnoConfigId,
            Instant fechaApertura,
            Instant fechaCierre,
            ShiftStatus estado,
            String observaciones
    ) {
        this(id, companyId, userId, null, tipoTurnoConfigId, null, null, null, fechaApertura, fechaCierre, estado, observaciones);
    }

    public enum ShiftStatus {
        ABIERTO,
        CERRADO
    }

    public boolean isOpen() {
        return estado == ShiftStatus.ABIERTO;
    }

    public String formatElapsedHours(Instant reference) {
        Instant end = fechaCierre != null ? fechaCierre : reference;
        if (fechaApertura == null || end == null || end.isBefore(fechaApertura)) {
            return "00:00";
        }
        Duration d = Duration.between(fechaApertura, end);
        long hours = d.toHours();
        long minutes = d.toMinutesPart();
        return "%02d:%02d".formatted(hours, minutes);
    }
}
