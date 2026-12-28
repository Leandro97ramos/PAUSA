package com.pausa.api.shifts.infrastructure.adapter.in.web;

import com.pausa.api.shifts.domain.exception.ShiftValidationException;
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
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/turnos")
public class ShiftController {

    private final ManageShiftUseCase manageShiftUseCase;
    private final ManageBusinessDayUseCase manageBusinessDayUseCase;

    public ShiftController(
            ManageShiftUseCase manageShiftUseCase,
            ManageBusinessDayUseCase manageBusinessDayUseCase
    ) {
        this.manageShiftUseCase = manageShiftUseCase;
        this.manageBusinessDayUseCase = manageBusinessDayUseCase;
    }

    public record HandoverRequest(
            @DecimalMin("0.00") BigDecimal saldo_final_real,
            Map<String, Integer> detalle_billetes,
            String observaciones_cierre,
            @NotNull Long tipo_turno_config_id,
            @NotNull Long empleado_entrante_id,
            String pin_rapido,
            Boolean migrar_caja,
            @DecimalMin("0.00") BigDecimal saldo_inicial_entrante
    ) {
    }

    public record HandoverResponse(
            Long turno_saliente_id,
            BigDecimal saldo_final_teorico_saliente,
            BigDecimal saldo_final_real_saliente,
            BigDecimal diferencia_saliente,
            String estado_caja_saliente,
            CurrentShiftResponse turno_entrante,
            List<String> advertencias,
            long pendientes_articulos_rapidos,
            long pendientes_retiros_sync
    ) {
        static HandoverResponse from(ManageBusinessDayUseCase.HandoverResult r) {
            return new HandoverResponse(
                    r.turnoSaliente().id(),
                    r.cajaSaliente().saldoFinalTeorico(),
                    r.cajaSaliente().saldoFinalReal(),
                    r.cajaSaliente().diferencia(),
                    r.cajaSaliente().estado(),
                    CurrentShiftResponse.fromActive(r.turnoEntrante()),
                    r.advertencias(),
                    r.pendientesArticulosRapidos(),
                    r.pendientesRetirosSync()
            );
        }
    }

    public record OpenShiftRequest(
            @NotNull Long tipo_turno_config_id,
            @NotNull @DecimalMin("0.00") BigDecimal fondo_caja_inicial,
            String observaciones
    ) {
    }

    public record CloseShiftRequest(
            @DecimalMin("0.00") BigDecimal saldo_final_real,
            Map<String, Integer> detalle_billetes,
            String observaciones
    ) {
    }

    public record CurrentShiftResponse(
            boolean activo,
            Long turno_id,
            Long jornada_id,
            Long turno_anterior_id,
            BigDecimal saldo_heredado,
            String estado,
            Long user_id,
            Long empleado_id,
            String empleado_nombre,
            String usuario,
            Long tipo_turno_config_id,
            String tipo_turno,
            Instant fecha_apertura,
            String horas_transcurridas,
            Long caja_sesion_id,
            BigDecimal saldo_inicial,
            String observaciones
    ) {
        static CurrentShiftResponse fromActive(ManageShiftUseCase.ActiveShiftView v) {
            return new CurrentShiftResponse(
                    true,
                    v.shift().id(),
                    v.shift().jornadaId(),
                    v.shift().turnoAnteriorId(),
                    v.shift().saldoHeredado(),
                    v.shift().estado().name(),
                    v.shift().userId(),
                    v.shift().empleadoId(),
                    v.usuarioNombre(),
                    v.usuarioNombre(),
                    v.shift().tipoTurnoConfigId(),
                    v.tipoTurnoNombre(),
                    v.shift().fechaApertura(),
                    v.horasTranscurridas(),
                    v.cashSession() != null ? v.cashSession().cajaSesionId() : null,
                    v.cashSession() != null ? v.cashSession().saldoInicial() : BigDecimal.ZERO,
                    v.shift().observaciones()
            );
        }

        static CurrentShiftResponse none() {
            return new CurrentShiftResponse(
                    false, null, null, null, null, "SIN_TURNO", null, null, null, null, null, null, null, "00:00", null, BigDecimal.ZERO, null
            );
        }
    }

    public record CloseShiftResponse(
            Long turno_id,
            String estado_turno,
            Instant fecha_cierre,
            Long caja_sesion_id,
            String estado_caja,
            BigDecimal saldo_inicial,
            BigDecimal saldo_final_teorico,
            BigDecimal saldo_final_real,
            BigDecimal diferencia,
            List<String> advertencias
    ) {
        static CloseShiftResponse from(ManageShiftUseCase.CloseShiftResult r) {
            var cs = r.cashSession();
            return new CloseShiftResponse(
                    r.shift().id(),
                    r.shift().estado().name(),
                    r.shift().fechaCierre(),
                    cs.cajaSesionId(),
                    cs.estado(),
                    cs.saldoInicial(),
                    cs.saldoFinalTeorico(),
                    cs.saldoFinalReal(),
                    cs.diferencia(),
                    r.advertencias()
            );
        }
    }

    public record ShiftHistoryItemResponse(
            Long turno_id,
            Long jornada_id,
            Long turno_anterior_id,
            BigDecimal saldo_heredado,
            Long user_id,
            Long empleado_id,
            String empleado_nombre,
            String usuario,
            String tipo_turno,
            String estado_turno,
            Instant fecha_apertura,
            Instant fecha_cierre,
            String duracion_horas,
            String observaciones,
            Long caja_sesion_id,
            String estado_caja,
            BigDecimal saldo_inicial,
            BigDecimal saldo_final_teorico,
            BigDecimal saldo_final_real,
            BigDecimal diferencia
    ) {
        static ShiftHistoryItemResponse from(ManageShiftUseCase.ShiftHistoryItemView v) {
            var cs = v.cashSession();
            return new ShiftHistoryItemResponse(
                    v.shift().id(),
                    v.shift().jornadaId(),
                    v.shift().turnoAnteriorId(),
                    v.shift().saldoHeredado(),
                    v.shift().userId(),
                    v.shift().empleadoId(),
                    v.usuarioNombre(),
                    v.usuarioNombre(),
                    v.tipoTurnoNombre(),
                    v.shift().estado().name(),
                    v.shift().fechaApertura(),
                    v.shift().fechaCierre(),
                    v.duracionHoras(),
                    v.shift().observaciones(),
                    cs != null ? cs.cajaSesionId() : null,
                    cs != null ? cs.estado() : null,
                    cs != null ? cs.saldoInicial() : null,
                    cs != null ? cs.saldoFinalTeorico() : null,
                    cs != null ? cs.saldoFinalReal() : null,
                    cs != null ? cs.diferencia() : null
            );
        }
    }

    public record PagedShiftHistoryResponse(
            List<ShiftHistoryItemResponse> items,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {
    }

    @GetMapping("/actual")
    public ResponseEntity<CurrentShiftResponse> getCurrent() {
        return ResponseEntity.ok(
                manageShiftUseCase.getCurrentShift()
                        .map(CurrentShiftResponse::fromActive)
                        .orElseGet(CurrentShiftResponse::none)
        );
    }

    @PostMapping("/abrir")
    public ResponseEntity<CurrentShiftResponse> open(@Valid @RequestBody OpenShiftRequest request) {
        var view = manageShiftUseCase.openShift(new ManageShiftUseCase.OpenShiftCommand(
                request.tipo_turno_config_id(),
                request.fondo_caja_inicial(),
                request.observaciones()
        ));
        return ResponseEntity.status(HttpStatus.CREATED).body(CurrentShiftResponse.fromActive(view));
    }

    @PostMapping("/cerrar")
    public ResponseEntity<CloseShiftResponse> close(@Valid @RequestBody CloseShiftRequest request) {
        var result = manageShiftUseCase.closeShift(new ManageShiftUseCase.CloseShiftCommand(
                request.saldo_final_real(),
                request.detalle_billetes(),
                request.observaciones()
        ));
        return ResponseEntity.ok(CloseShiftResponse.from(result));
    }

    @PostMapping("/relevo")
    public ResponseEntity<HandoverResponse> handover(@Valid @RequestBody HandoverRequest request) {
        var result = manageBusinessDayUseCase.handover(new ManageBusinessDayUseCase.HandoverCommand(
                request.saldo_final_real(),
                request.detalle_billetes(),
                request.observaciones_cierre(),
                request.tipo_turno_config_id(),
                request.empleado_entrante_id(),
                request.pin_rapido(),
                request.migrar_caja(),
                request.saldo_inicial_entrante()
        ));
        return ResponseEntity.ok(HandoverResponse.from(result));
    }

    @GetMapping("/historial")
    public ResponseEntity<PagedShiftHistoryResponse> history(
            @RequestParam(required = false) Long jornadaId,
            @RequestParam(required = false) Long turnoId,
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) Long empleadoId,
            @RequestParam(required = false) String desde,
            @RequestParam(required = false) String hasta,
            @RequestParam(required = false) Boolean soloConDiferencia,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        var result = manageShiftUseCase.getHistory(
                new ManageShiftUseCase.ShiftSearchFilter(
                        jornadaId,
                        turnoId,
                        estado,
                        empleadoId,
                        parseBoundaryInstant(desde, false),
                        parseBoundaryInstant(hasta, true),
                        soloConDiferencia
                ),
                page,
                size
        );
        return ResponseEntity.ok(new PagedShiftHistoryResponse(
                result.items().stream().map(ShiftHistoryItemResponse::from).toList(),
                result.page(),
                result.size(),
                result.totalElements(),
                result.totalPages()
        ));
    }

    private static Instant parseBoundaryInstant(String raw, boolean endOfDay) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        try {
            if (trimmed.length() == 10) {
                LocalDate date = LocalDate.parse(trimmed);
                return endOfDay
                        ? date.atTime(LocalTime.of(23, 59, 59, 999_000_000)).toInstant(ZoneOffset.UTC)
                        : date.atStartOfDay().toInstant(ZoneOffset.UTC);
            }
            return Instant.parse(trimmed);
        } catch (DateTimeParseException ex) {
            throw new ShiftValidationException("TUR_INVALID_DATE_FORMAT", "Formato de fecha inválido: " + trimmed);
        }
    }
}
