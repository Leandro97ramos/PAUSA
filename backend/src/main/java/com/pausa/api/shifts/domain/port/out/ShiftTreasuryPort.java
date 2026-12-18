package com.pausa.api.shifts.domain.port.out;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

/**
 * Puerto de integración 1:1 entre Turnos (01.3) y Sesiones de Caja de Tesorería (01.2) (RN-TUR-03).
 */
public interface ShiftTreasuryPort {

    record CashSessionSnapshot(
            Long cajaSesionId,
            Long turnoId,
            BigDecimal saldoInicial,
            BigDecimal saldoFinalTeorico,
            BigDecimal saldoFinalReal,
            BigDecimal diferencia,
            String estado
    ) {
    }

    CashSessionSnapshot openCashSession(
            Long companyId,
            Long turnoId,
            Long userId,
            BigDecimal saldoInicial
    );

    CashSessionSnapshot closeCashSession(
            Long turnoId,
            BigDecimal saldoFinalReal,
            Map<String, Integer> detalleBilletes
    );

    Optional<CashSessionSnapshot> findByTurnoId(Long turnoId);
}
