package com.pausa.api.treasury.domain.port.in;

import com.pausa.api.treasury.domain.model.CashMovement;
import com.pausa.api.treasury.domain.model.CashSession;

import java.math.BigDecimal;
import java.time.Instant;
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

    record MovementSearchFilter(
            Long turnoId,
            Long jornadaId,
            Instant desde,
            Instant hasta,
            String tipo,
            Boolean incluirRetiros,
            String destino,
            Long tipoMovimientoConfigId,
            Long empleadoId,
            String q
    ) {
    }

    record MovementHistoryItemView(
            Long id,
            String origen,
            String tipo,
            Long cajaSesionId,
            Long turnoId,
            Long jornadaId,
            Long userId,
            Long empleadoId,
            String empleadoNombre,
            boolean esIngreso,
            BigDecimal monto,
            String destino,
            String descripcion,
            Long tipoMovimientoConfigId,
            String tipoMovimientoNombre,
            String referenciaExterna,
            String syncStatus,
            Instant fechaMovimiento
    ) {
    }

    record PagedMovementsView(
            List<MovementHistoryItemView> items,
            int page,
            int size,
            long totalElements,
            int totalPages,
            BigDecimal totalIngresos,
            BigDecimal totalEgresos,
            BigDecimal totalRetirosCajaFuerte,
            BigDecimal saldoNeto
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

    PagedMovementsView listMovements(MovementSearchFilter filter, int page, int size);
}
