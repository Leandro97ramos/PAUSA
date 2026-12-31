package com.pausa.api.treasury.infrastructure.adapter.in.web;

import com.pausa.api.subscriptions.infrastructure.adapter.in.web.RequiresFeature;
import com.pausa.api.treasury.domain.model.SafeBoxWithdrawal;
import com.pausa.api.treasury.domain.port.in.SafeBoxUseCase;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1/tesoreria/caja-fuerte")
public class SafeBoxController {

    private final SafeBoxUseCase safeBoxUseCase;

    public SafeBoxController(SafeBoxUseCase safeBoxUseCase) {
        this.safeBoxUseCase = safeBoxUseCase;
    }

    public record RegisterSafeBoxWithdrawalRequest(
            @NotNull @DecimalMin(value = "0.01", message = "El monto debe ser mayor a 0") BigDecimal monto,
            @Size(max = 500) String observaciones,
            Boolean confirmar_sin_saldo
    ) {
    }

    public record SafeBoxWithdrawalResponse(
            Long retiro_id,
            Long caja_sesion_id,
            Long user_id,
            BigDecimal monto,
            Instant fecha_retiro,
            String observaciones,
            String sync_status,
            int sync_intentos,
            Instant fecha_sincronizacion,
            String mensaje
    ) {
        static SafeBoxWithdrawalResponse from(SafeBoxWithdrawal w, String mensaje) {
            return new SafeBoxWithdrawalResponse(
                    w.id(),
                    w.cajaSesionId(),
                    w.userId(),
                    w.monto(),
                    w.fechaRetiro(),
                    w.observaciones(),
                    w.syncStatus().name(),
                    w.syncIntentos(),
                    w.fechaSincronizacion(),
                    mensaje
            );
        }
    }

    public record SafeBoxListResponse(
            BigDecimal total_acumulado,
            long pendientes_sync,
            long errores_sync,
            boolean google_sheets_configurado,
            List<SafeBoxWithdrawalResponse> retiros
    ) {
    }

    public record SyncBatchResponse(
            int procesados,
            int sincronizados,
            int pendientes,
            int con_error,
            boolean google_sheets_configurado,
            String mensaje
    ) {
    }

    @PostMapping("/retiro")
    public ResponseEntity<SafeBoxWithdrawalResponse> registerWithdrawal(
            @Valid @RequestBody RegisterSafeBoxWithdrawalRequest request
    ) {
        SafeBoxWithdrawal created = safeBoxUseCase.registerWithdrawal(
                new SafeBoxUseCase.RegisterSafeBoxWithdrawalCommand(
                        request.monto(),
                        request.observaciones(),
                        Boolean.TRUE.equals(request.confirmar_sin_saldo)
                )
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(
                SafeBoxWithdrawalResponse.from(created, "Retiro guardado. Sincronización encolada.")
        );
    }

    @GetMapping("/retiros")
    public ResponseEntity<SafeBoxListResponse> listWithdrawals(
            @RequestParam(required = false) String syncStatus,
            @RequestParam(defaultValue = "false") boolean soloSesionActual
    ) {
        var view = safeBoxUseCase.listWithdrawals(syncStatus, soloSesionActual);
        return ResponseEntity.ok(new SafeBoxListResponse(
                view.totalAcumulado(),
                view.pendientesSync(),
                view.erroresSync(),
                view.googleSheetsConfigurado(),
                view.retiros().stream().map(w -> SafeBoxWithdrawalResponse.from(w, null)).toList()
        ));
    }

    @PostMapping("/retiros/{id}/reintentar")
    @RequiresFeature("caja_fuerte_sheets")
    public ResponseEntity<SafeBoxWithdrawalResponse> retrySingle(@PathVariable Long id) {
        SafeBoxWithdrawal updated = safeBoxUseCase.retryWithdrawalSync(id);
        String msg = updated.syncStatus() == SafeBoxWithdrawal.SyncStatus.SINCRONIZADO
                ? "Retiro sincronizado con Google Sheets."
                : "Estado actual de sincronización: " + updated.syncStatus().name();
        return ResponseEntity.ok(SafeBoxWithdrawalResponse.from(updated, msg));
    }

    @PostMapping("/sincronizar")
    @RequiresFeature("caja_fuerte_sheets")
    public ResponseEntity<SyncBatchResponse> forceSync() {
        var result = safeBoxUseCase.forceSyncPendingByCurrentCompany();
        return ResponseEntity.ok(new SyncBatchResponse(
                result.procesados(),
                result.sincronizados(),
                result.pendientes(),
                result.conError(),
                result.googleSheetsConfigurado(),
                result.mensaje()
        ));
    }
}
