package com.pausa.api.shifts.domain.port.out;

import java.util.List;

/**
 * Puerto para consultar advertencias informativas (no bloqueantes) al cerrar turno (RN-TUR-05).
 */
public interface PendingShiftWarningsPort {

    List<String> findPendingWarnings(Long companyId, Long turnoId);
}
