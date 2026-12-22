package com.pausa.api.treasury.domain.port.out;

import java.math.BigDecimal;

/**
 * Puertos/hooks limpios para flujos de efectivo de otros módulos en próximos sprints (RN-CAJ-01):
 * POS (01.1), Fiados (01.5) y Caja Fuerte (01.9).
 */
public interface ExternalCashFlowsPort {

    BigDecimal sumVentasEfectivoByTurno(Long turnoId);

    BigDecimal sumVentasTransferenciaByTurno(Long turnoId);

    BigDecimal sumGananciaEstimadaByTurno(Long turnoId);

    BigDecimal sumAbonosFiadosEfectivoByCajaSesion(Long cajaSesionId);

    default BigDecimal sumAbonosFiadosTransferenciaByCajaSesion(Long cajaSesionId) {
        return BigDecimal.ZERO;
    }

    BigDecimal sumRetirosCajaFuerteByCajaSesion(Long cajaSesionId);

    BigDecimal sumDevolucionesEfectivoByTurno(Long turnoId);
}
