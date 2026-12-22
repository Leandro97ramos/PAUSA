package com.pausa.api.treasury.domain.port.in;

import com.pausa.api.treasury.domain.model.CashMovement;
import com.pausa.api.treasury.domain.model.CashSession;

import java.math.BigDecimal;
import java.util.List;

public interface TreasuryUseCase {

    record RegisterMovementCommand(
            Boolean esIngreso,
            BigDecimal monto,
            String descripcion,
            String destino,
            Long tipoMovimientoConfigId,
            String referenciaExterna,
            String comprobanteUrl,
            boolean confirmarSinSaldo
    ) {
    }

    record MovementItemView(
            CashMovement movement,
            String tipoMovimientoNombre
    ) {
    }

    record CashDashboardView(
            CashSession session,
            BigDecimal saldoInicial,
            BigDecimal ventasEfectivo,
            BigDecimal ventasTransferencia,
            BigDecimal abonosFiadosEfectivo,
            BigDecimal abonosFiadosTransferencia,
            BigDecimal retirosCajaFuerte,
            BigDecimal ganadoTurno,
            BigDecimal ingresosManuales,
            BigDecimal egresosManuales,
            BigDecimal totalIngresos,
            BigDecimal totalEgresos,
            BigDecimal efectivoTeorico,
            List<MovementItemView> movimientos
    ) {
    }

    CashDashboardView getCurrentCashDashboard();

    MovementItemView registerMovement(RegisterMovementCommand command);
}
