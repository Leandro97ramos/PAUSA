package com.pausa.api.shifts.domain.port.in;

import com.pausa.api.shifts.domain.model.Shift;
import com.pausa.api.shifts.domain.port.out.ShiftTreasuryPort;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface ManageShiftUseCase {

    record OpenShiftCommand(
            Long tipoTurnoConfigId,
            BigDecimal fondoCajaInicial,
            String observaciones
    ) {
    }

    record CloseShiftCommand(
            BigDecimal saldoFinalReal,
            Map<String, Integer> detalleBilletes,
            String observaciones
    ) {
    }

    record ActiveShiftView(
            Shift shift,
            String usuarioNombre,
            String tipoTurnoNombre,
            String horasTranscurridas,
            ShiftTreasuryPort.CashSessionSnapshot cashSession
    ) {
    }

    record CloseShiftResult(
            Shift shift,
            ShiftTreasuryPort.CashSessionSnapshot cashSession,
            List<String> advertencias
    ) {
    }

    record ShiftHistoryItemView(
            Shift shift,
            String usuarioNombre,
            String tipoTurnoNombre,
            String duracionHoras,
            ShiftTreasuryPort.CashSessionSnapshot cashSession
    ) {
    }

    record PagedShiftHistory(
            List<ShiftHistoryItemView> items,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {
    }

    ActiveShiftView openShift(OpenShiftCommand command);

    CloseShiftResult closeShift(CloseShiftCommand command);

    Optional<ActiveShiftView> getCurrentShift();

    PagedShiftHistory getHistory(int page, int size);
}
