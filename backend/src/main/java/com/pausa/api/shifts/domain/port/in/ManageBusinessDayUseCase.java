package com.pausa.api.shifts.domain.port.in;

import com.pausa.api.shifts.domain.model.BusinessDay;
import com.pausa.api.shifts.domain.model.Shift;
import com.pausa.api.shifts.domain.port.out.JornadaConsolidationPort;
import com.pausa.api.shifts.domain.port.out.ShiftTreasuryPort;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public interface ManageBusinessDayUseCase {

    record StartDayCommand(
            Long tipoTurnoConfigId,
            Long empleadoId,
            String pinRapido,
            BigDecimal fondoInicial,
            String observaciones
    ) {
    }

    record HandoverCommand(
            BigDecimal saldoFinalReal,
            Map<String, Integer> detalleBilletes,
            String observacionesCierre,
            Long tipoTurnoConfigId,
            Long empleadoEntranteId,
            String pinRapido,
            Boolean migrarCaja,
            BigDecimal saldoInicialEntrante
    ) {
    }

    record EndDayCommand(
            BigDecimal saldoFinalReal,
            Map<String, Integer> detalleBilletes,
            String observaciones
    ) {
    }

    record CurrentDayView(
            BusinessDay jornada,
            ManageShiftUseCase.ActiveShiftView turnoActivo,
            BigDecimal ultimoSaldoCierre
    ) {
    }

    record HandoverResult(
            Shift turnoSaliente,
            ShiftTreasuryPort.CashSessionSnapshot cajaSaliente,
            ManageShiftUseCase.ActiveShiftView turnoEntrante,
            List<String> advertencias,
            long pendientesArticulosRapidos,
            long pendientesRetirosSync
    ) {
    }

    record JornadaSummaryView(
            BusinessDay jornada,
            String abiertaPorNombre,
            String cerradaPorNombre,
            List<ManageShiftUseCase.ShiftHistoryItemView> turnos,
            List<JornadaConsolidationPort.PaymentMethodTotal> ventasPorMedioPago,
            BigDecimal totalIngresosCaja,
            BigDecimal totalEgresosCaja,
            BigDecimal totalRetirosCajaFuerte,
            BigDecimal diferenciaAcumulada,
            List<String> advertencias
    ) {
    }

    record BusinessDaySearchFilter(
            Long jornadaId,
            Long turnoId,
            String estado,
            Long empleadoId,
            Instant desde,
            Instant hasta,
            Boolean soloConDiferencia
    ) {
        public static BusinessDaySearchFilter empty() {
            return new BusinessDaySearchFilter(null, null, null, null, null, null, null);
        }
    }

    CurrentDayView startDay(StartDayCommand command);

    CurrentDayView getCurrentDay();

    HandoverResult handover(HandoverCommand command);

    JornadaSummaryView endDay(EndDayCommand command);

    List<JornadaSummaryView> listBusinessDays(BusinessDaySearchFilter filter);

    default List<JornadaSummaryView> listBusinessDays() {
        return listBusinessDays(BusinessDaySearchFilter.empty());
    }

    JornadaSummaryView getSummary(Long jornadaId);
}
