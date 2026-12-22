package com.pausa.api.treasury.domain.port.out;

import java.math.BigDecimal;

/**
 * Puerto de consulta de flujos de ventas y devoluciones de POS para Tesorería (RN-CAJ-01).
 */
public interface SalesCashFlowsPort {

    BigDecimal sumVentasEfectivoByTurno(Long turnoId);

    BigDecimal sumVentasTransferenciaByTurno(Long turnoId);

    BigDecimal sumGananciaEstimadaByTurno(Long turnoId);

    BigDecimal sumDevolucionesEfectivoByTurno(Long turnoId);
}
