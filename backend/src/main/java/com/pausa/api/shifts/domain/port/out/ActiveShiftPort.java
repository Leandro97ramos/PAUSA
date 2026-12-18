package com.pausa.api.shifts.domain.port.out;

import java.time.Instant;
import java.util.Optional;

/**
 * Puerto reutilizable entre módulos para validar turno ABIERTO (RN-TUR-01).
 */
public interface ActiveShiftPort {

    record ActiveShiftInfo(
            Long turnoId,
            Long companyId,
            Long userId,
            Long tipoTurnoConfigId,
            Instant fechaApertura
    ) {
    }

    Optional<ActiveShiftInfo> findOpenShift(Long companyId, Long userId);

    ActiveShiftInfo requireOpenShift(Long companyId, Long userId);
}
