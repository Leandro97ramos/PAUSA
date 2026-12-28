package com.pausa.api.shifts.domain.port.in;

import com.pausa.api.shifts.domain.model.Shift;
import com.pausa.api.shifts.domain.port.out.ShiftTreasuryPort;

import java.math.BigDecimal;
import java.time.Instant;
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

    record ShiftSearchFilter(
            Long jornadaId,
            Long turnoId,
            String estado,
            Long empleadoId,
            Instant desde,
            Instant hasta,
            Boolean soloConDiferencia
    ) {
        public static ShiftSearchFilter empty() {
            return new ShiftSearchFilter(null, null, null, null, null, null, null);
        }

        public boolean isEmpty() {
            return jornadaId == null
                    && turnoId == null
                    && (estado == null || estado.isBlank() || "TODOS".equalsIgnoreCase(estado.trim()))
                    && empleadoId == null
                    && desde == null
                    && hasta == null
                    && !Boolean.TRUE.equals(soloConDiferencia);
        }
    }

    ActiveShiftView openShift(OpenShiftCommand command);

    CloseShiftResult closeShift(CloseShiftCommand command);

    Optional<ActiveShiftView> getCurrentShift();

    PagedShiftHistory getHistory(ShiftSearchFilter filter, int page, int size);

    default PagedShiftHistory getHistory(int page, int size) {
        return getHistory(ShiftSearchFilter.empty(), page, size);
    }
}
