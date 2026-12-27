package com.pausa.api.shifts.infrastructure.adapter.in.web;

import com.pausa.api.shifts.domain.port.in.ManageBusinessDayUseCase;
import com.pausa.api.shifts.domain.port.in.ManageShiftUseCase;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/jornadas")
public class BusinessDayController {

    private final ManageBusinessDayUseCase manageBusinessDayUseCase;

    public BusinessDayController(ManageBusinessDayUseCase manageBusinessDayUseCase) {
        this.manageBusinessDayUseCase = manageBusinessDayUseCase;
    }

    public record StartDayRequest(
            @NotNull Long tipo_turno_config_id,
            Long empleado_id,
            String pin_rapido,
            @NotNull @DecimalMin("0.00") BigDecimal fondo_inicial,
            String observaciones
    ) {
    }

    public record EndDayRequest(
            @DecimalMin("0.00") BigDecimal saldo_final_real,
            Map<String, Integer> detalle_billetes,
            String observaciones
    ) {
    }

    public record JornadaInfoResponse(
            Long id,
            String estado,
            Long abierta_por_user_id,
            Long cerrada_por_user_id,
            Long abierta_por_empleado_id,
            Long cerrada_por_empleado_id,
            Instant fecha_apertura,
            Instant fecha_cierre,
            BigDecimal fondo_inicial,
            BigDecimal saldo_final_consolidado,
            String observaciones
    ) {
        static JornadaInfoResponse from(com.pausa.api.shifts.domain.model.BusinessDay j) {
            return new JornadaInfoResponse(
                    j.id(),
                    j.estado().name(),
                    j.abiertaPorUserId(),
                    j.cerradaPorUserId(),
                    j.abiertaPorEmpleadoId(),
                    j.cerradaPorEmpleadoId(),
                    j.fechaApertura(),
                    j.fechaCierre(),
                    j.fondoInicial(),
                    j.saldoFinalConsolidado(),
                    j.observaciones()
            );
        }
    }

    public record CurrentDayResponse(
            boolean abierta,
            JornadaInfoResponse jornada,
            ShiftController.CurrentShiftResponse turno_activo,
            BigDecimal ultimo_saldo_cierre
    ) {
        static CurrentDayResponse from(ManageBusinessDayUseCase.CurrentDayView v) {
            return new CurrentDayResponse(
                    v.jornada() != null,
                    v.jornada() != null ? JornadaInfoResponse.from(v.jornada()) : null,
                    v.turnoActivo() != null
                            ? ShiftController.CurrentShiftResponse.fromActive(v.turnoActivo())
                            : ShiftController.CurrentShiftResponse.none(),
                    v.ultimoSaldoCierre()
            );
        }
    }

    public record PaymentMethodTotalResponse(
            String codigo,
            String nombre,
            BigDecimal total
    ) {
    }

    public record JornadaSummaryResponse(
            JornadaInfoResponse jornada,
            String abierta_por_nombre,
            String cerrada_por_nombre,
            List<ShiftController.ShiftHistoryItemResponse> turnos,
            List<PaymentMethodTotalResponse> ventas_por_medio_pago,
            BigDecimal total_ingresos_caja,
            BigDecimal total_egresos_caja,
            BigDecimal total_retiros_caja_fuerte,
            BigDecimal diferencia_acumulada,
            List<String> advertencias
    ) {
        static JornadaSummaryResponse from(ManageBusinessDayUseCase.JornadaSummaryView v) {
            return new JornadaSummaryResponse(
                    JornadaInfoResponse.from(v.jornada()),
                    v.abiertaPorNombre(),
                    v.cerradaPorNombre(),
                    v.turnos().stream().map(ShiftController.ShiftHistoryItemResponse::from).toList(),
                    v.ventasPorMedioPago().stream()
                            .map(pm -> new PaymentMethodTotalResponse(pm.codigo(), pm.nombre(), pm.total()))
                            .toList(),
                    v.totalIngresosCaja(),
                    v.totalEgresosCaja(),
                    v.totalRetirosCajaFuerte(),
                    v.diferenciaAcumulada(),
                    v.advertencias()
            );
        }
    }

    @PostMapping("/iniciar")
    public ResponseEntity<CurrentDayResponse> startDay(@Valid @RequestBody StartDayRequest request) {
        var view = manageBusinessDayUseCase.startDay(new ManageBusinessDayUseCase.StartDayCommand(
                request.tipo_turno_config_id(),
                request.empleado_id(),
                request.pin_rapido(),
                request.fondo_inicial(),
                request.observaciones()
        ));
        return ResponseEntity.status(HttpStatus.CREATED).body(CurrentDayResponse.from(view));
    }

    @GetMapping("/actual")
    public ResponseEntity<CurrentDayResponse> getCurrentDay() {
        return ResponseEntity.ok(CurrentDayResponse.from(manageBusinessDayUseCase.getCurrentDay()));
    }

    @PostMapping("/terminar")
    public ResponseEntity<JornadaSummaryResponse> endDay(@Valid @RequestBody EndDayRequest request) {
        var summary = manageBusinessDayUseCase.endDay(new ManageBusinessDayUseCase.EndDayCommand(
                request.saldo_final_real(),
                request.detalle_billetes(),
                request.observaciones()
        ));
        return ResponseEntity.ok(JornadaSummaryResponse.from(summary));
    }

    @GetMapping
    public ResponseEntity<List<JornadaSummaryResponse>> list() {
        return ResponseEntity.ok(
                manageBusinessDayUseCase.listBusinessDays().stream()
                        .map(JornadaSummaryResponse::from)
                        .toList()
        );
    }

    @GetMapping("/{id}/resumen")
    public ResponseEntity<JornadaSummaryResponse> getSummary(@PathVariable Long id) {
        return ResponseEntity.ok(JornadaSummaryResponse.from(manageBusinessDayUseCase.getSummary(id)));
    }
}
