package com.pausa.api.treasury.infrastructure.adapter.in.web;

import com.pausa.api.shared.domain.exception.DomainException;
import com.pausa.api.treasury.domain.port.in.TreasuryUseCase;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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

@RestController
@RequestMapping("/api/v1/tesoreria")
public class TreasuryController {

    private final TreasuryUseCase treasuryUseCase;

    public TreasuryController(TreasuryUseCase treasuryUseCase) {
        this.treasuryUseCase = treasuryUseCase;
    }

    public record RegisterMovementRequest(
            @NotNull Boolean es_ingreso,
            @NotNull @DecimalMin(value = "0.01", message = "El monto debe ser mayor a 0") BigDecimal monto,
            @NotBlank String descripcion,
            @NotBlank @Size(max = 100) String destino,
            Long tipo_movimiento_config_id,
            @Size(max = 100) String referencia_externa,
            @Size(max = 255) String comprobante_url,
            Boolean confirmar_sin_saldo
    ) {
        TreasuryUseCase.RegisterMovementCommand toCommand() {
            return new TreasuryUseCase.RegisterMovementCommand(
                    es_ingreso,
                    monto,
                    descripcion,
                    destino,
                    tipo_movimiento_config_id,
                    referencia_externa,
                    comprobante_url,
                    Boolean.TRUE.equals(confirmar_sin_saldo)
            );
        }
    }

    public record CashMovementResponse(
            Long id,
            Long caja_sesion_id,
            Long user_id,
            Boolean es_ingreso,
            BigDecimal monto,
            String destino,
            String descripcion,
            Long tipo_movimiento_config_id,
            String tipo_movimiento_nombre,
            String referencia_externa,
            String comprobante_url,
            Instant fecha_movimiento
    ) {
        static CashMovementResponse from(TreasuryUseCase.MovementItemView v) {
            var m = v.movement();
            return new CashMovementResponse(
                    m.id(),
                    m.cajaSesionId(),
                    m.userId(),
                    m.esIngreso(),
                    m.monto(),
                    m.destino(),
                    m.descripcion(),
                    m.tipoMovimientoConfigId(),
                    v.tipoMovimientoNombre(),
                    m.referenciaExterna(),
                    m.comprobanteUrl(),
                    m.fechaMovimiento()
            );
        }
    }

    public record CashDashboardResponse(
            Long caja_sesion_id,
            Long turno_id,
            String estado,
            Instant fecha_apertura,
            BigDecimal saldo_inicial,
            BigDecimal ventas_efectivo,
            BigDecimal ventas_transferencia,
            BigDecimal abonos_fiados_efectivo,
            BigDecimal abonos_fiados_transferencia,
            BigDecimal retiros_caja_fuerte,
            BigDecimal ganado_turno,
            BigDecimal ingresos_manuales,
            BigDecimal egresos_manuales,
            BigDecimal total_ingresos,
            BigDecimal total_egresos,
            BigDecimal efectivo_teorico,
            List<CashMovementResponse> movimientos
    ) {
        static CashDashboardResponse from(TreasuryUseCase.CashDashboardView d) {
            return new CashDashboardResponse(
                    d.session().id(),
                    d.session().turnoId(),
                    d.session().estado().name(),
                    d.session().fechaApertura(),
                    d.saldoInicial(),
                    d.ventasEfectivo(),
                    d.ventasTransferencia(),
                    d.abonosFiadosEfectivo(),
                    d.abonosFiadosTransferencia(),
                    d.retirosCajaFuerte(),
                    d.ganadoTurno(),
                    d.ingresosManuales(),
                    d.egresosManuales(),
                    d.totalIngresos(),
                    d.totalEgresos(),
                    d.efectivoTeorico(),
                    d.movimientos().stream().map(CashMovementResponse::from).toList()
            );
        }
    }

    public record MovementHistoryItemResponse(
            Long id,
            String origen,
            String tipo,
            Long caja_sesion_id,
            Long turno_id,
            Long jornada_id,
            Long user_id,
            Long empleado_id,
            String empleado_nombre,
            Boolean es_ingreso,
            BigDecimal monto,
            String destino,
            String descripcion,
            Long tipo_movimiento_config_id,
            String tipo_movimiento_nombre,
            String referencia_externa,
            String sync_status,
            Instant fecha_movimiento
    ) {
        static MovementHistoryItemResponse from(TreasuryUseCase.MovementHistoryItemView v) {
            return new MovementHistoryItemResponse(
                    v.id(),
                    v.origen(),
                    v.tipo(),
                    v.cajaSesionId(),
                    v.turnoId(),
                    v.jornadaId(),
                    v.userId(),
                    v.empleadoId(),
                    v.empleadoNombre(),
                    v.esIngreso(),
                    v.monto(),
                    v.destino(),
                    v.descripcion(),
                    v.tipoMovimientoConfigId(),
                    v.tipoMovimientoNombre(),
                    v.referenciaExterna(),
                    v.syncStatus(),
                    v.fechaMovimiento()
            );
        }
    }

    public record PagedCashMovementsResponse(
            List<MovementHistoryItemResponse> items,
            int page,
            int size,
            long totalElements,
            int totalPages,
            BigDecimal total_ingresos,
            BigDecimal total_egresos,
            BigDecimal total_retiros_caja_fuerte,
            BigDecimal saldo_neto
    ) {
    }

    @GetMapping("/caja-actual")
    public ResponseEntity<CashDashboardResponse> getCurrentCash() {
        return ResponseEntity.ok(CashDashboardResponse.from(treasuryUseCase.getCurrentCashDashboard()));
    }

    @GetMapping("/movimientos")
    public ResponseEntity<PagedCashMovementsResponse> listMovements(
            @RequestParam(required = false) Long turnoId,
            @RequestParam(required = false) Long jornadaId,
            @RequestParam(required = false) String desde,
            @RequestParam(required = false) String hasta,
            @RequestParam(required = false) String tipo,
            @RequestParam(defaultValue = "true") boolean incluirRetiros,
            @RequestParam(required = false) String destino,
            @RequestParam(required = false) Long tipoMovimientoConfigId,
            @RequestParam(required = false) Long empleadoId,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        var paged = treasuryUseCase.listMovements(
                new TreasuryUseCase.MovementSearchFilter(
                        turnoId,
                        jornadaId,
                        parseBoundaryInstant(desde, false),
                        parseBoundaryInstant(hasta, true),
                        tipo,
                        incluirRetiros,
                        destino,
                        tipoMovimientoConfigId,
                        empleadoId,
                        q
                ),
                page,
                size
        );
        return ResponseEntity.ok(new PagedCashMovementsResponse(
                paged.items().stream().map(MovementHistoryItemResponse::from).toList(),
                paged.page(),
                paged.size(),
                paged.totalElements(),
                paged.totalPages(),
                paged.totalIngresos(),
                paged.totalEgresos(),
                paged.totalRetirosCajaFuerte(),
                paged.saldoNeto()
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
            throw new DomainException("CAJ_INVALID_DATE_FORMAT", "Formato de fecha inválido: " + trimmed) {};
        }
    }

    @PostMapping("/movimientos")
    public ResponseEntity<CashMovementResponse> registerMovement(
            @Valid @RequestBody RegisterMovementRequest request
    ) {
        var created = treasuryUseCase.registerMovement(request.toCommand());
        return ResponseEntity.status(HttpStatus.CREATED).body(CashMovementResponse.from(created));
    }

    @PostMapping("/movimientos/rapido")
    public ResponseEntity<CashMovementResponse> registerQuickMovement(
            @Valid @RequestBody RegisterMovementRequest request
    ) {
        var created = treasuryUseCase.registerMovement(request.toCommand());
        return ResponseEntity.status(HttpStatus.CREATED).body(CashMovementResponse.from(created));
    }
}
