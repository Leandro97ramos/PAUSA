package com.pausa.api.treasury.application.service;

import com.pausa.api.shared.domain.exception.DomainException;
import com.pausa.api.shared.domain.exception.ResourceNotFoundException;
import com.pausa.api.shared.domain.port.out.CurrentUserPort;
import com.pausa.api.shifts.domain.port.out.ActiveShiftPort;
import com.pausa.api.treasury.domain.exception.InsufficientTheoreticalCashWarningException;
import com.pausa.api.treasury.domain.model.CashSession;
import com.pausa.api.treasury.domain.model.SafeBoxWithdrawal;
import com.pausa.api.treasury.domain.model.TheoreticalCashCalculator;
import com.pausa.api.treasury.domain.port.in.SafeBoxUseCase;
import com.pausa.api.treasury.domain.port.out.CashMovementRepositoryPort;
import com.pausa.api.treasury.domain.port.out.CashSessionRepositoryPort;
import com.pausa.api.treasury.domain.port.out.ExternalCashFlowsPort;
import com.pausa.api.treasury.domain.port.out.SafeBoxExternalSyncPort;
import com.pausa.api.treasury.domain.port.out.SafeBoxWithdrawalRepositoryPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class SafeBoxService implements SafeBoxUseCase {

    private static final int BATCH_LIMIT = 50;

    private final SafeBoxWithdrawalRepositoryPort safeBoxRepository;
    private final SafeBoxExternalSyncPort externalSyncPort;
    private final CashSessionRepositoryPort cashSessionRepository;
    private final CashMovementRepositoryPort cashMovementRepository;
    private final ExternalCashFlowsPort externalCashFlowsPort;
    private final ActiveShiftPort activeShiftPort;
    private final CurrentUserPort currentUserPort;
    private final int maxRetries;

    public SafeBoxService(
            SafeBoxWithdrawalRepositoryPort safeBoxRepository,
            SafeBoxExternalSyncPort externalSyncPort,
            CashSessionRepositoryPort cashSessionRepository,
            CashMovementRepositoryPort cashMovementRepository,
            ExternalCashFlowsPort externalCashFlowsPort,
            ActiveShiftPort activeShiftPort,
            CurrentUserPort currentUserPort,
            @Value("${pausa.safebox.google-sheets.max-retries:5}") int maxRetries
    ) {
        this.safeBoxRepository = safeBoxRepository;
        this.externalSyncPort = externalSyncPort;
        this.cashSessionRepository = cashSessionRepository;
        this.cashMovementRepository = cashMovementRepository;
        this.externalCashFlowsPort = externalCashFlowsPort;
        this.activeShiftPort = activeShiftPort;
        this.currentUserPort = currentUserPort;
        this.maxRetries = Math.max(1, maxRetries);
    }

    @Override
    @Transactional
    public SafeBoxWithdrawal registerWithdrawal(RegisterSafeBoxWithdrawalCommand command) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        Long userId = currentUserPort.getCurrentUserId();

        // RN-TUR-01: Turno ABIERTO obligatorio
        var activeShift = activeShiftPort.requireOpenShift(companyId, userId);
        CashSession session = cashSessionRepository.findByTurnoId(activeShift.turnoId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "CAJ_SESSION_NOT_FOUND",
                        "Sesión de caja no encontrada para el turno activo"
                ));

        if (command.monto() == null || command.monto().compareTo(BigDecimal.ZERO) <= 0) {
            throw new DomainException("SAF_INVALID_AMOUNT", "El monto del retiro debe ser mayor a cero") {};
        }

        BigDecimal monto = command.monto().setScale(4, RoundingMode.HALF_UP);
        BigDecimal efectivoTeorico = calculateLiveTheoreticalCash(session);

        // RN-CAJ-02: Advertencia no bloqueante con opción "Confirmar igual" si supera el efectivo teórico
        if (monto.compareTo(efectivoTeorico) > 0 && !command.confirmarSinSaldo()) {
            throw new InsufficientTheoreticalCashWarningException(monto, efectivoTeorico);
        }

        String obs = (command.observaciones() != null && !command.observaciones().isBlank())
                ? command.observaciones().trim()
                : null;

        // RN-CAJ-05: Guardar localmente primero con PENDIENTE_SYNC y sync_intentos = 0
        return safeBoxRepository.save(new SafeBoxWithdrawal(
                null,
                session.id(),
                userId,
                monto,
                Instant.now(),
                obs,
                SafeBoxWithdrawal.SyncStatus.PENDIENTE_SYNC,
                0,
                null
        ));
    }

    @Override
    public SafeBoxListView listWithdrawals(String syncStatusFilter, boolean soloSesionActual) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        Long userId = currentUserPort.getCurrentUserId();

        Long cajaSesionFilter = null;
        if (soloSesionActual) {
            cajaSesionFilter = activeShiftPort.findOpenShift(companyId, userId)
                    .flatMap(shift -> cashSessionRepository.findByTurnoId(shift.turnoId()))
                    .map(CashSession::id)
                    .orElse(-1L);
        }

        String normalizedStatus = (syncStatusFilter == null || syncStatusFilter.isBlank()
                || "TODOS".equalsIgnoreCase(syncStatusFilter))
                ? null
                : syncStatusFilter.trim().toUpperCase();

        List<SafeBoxWithdrawal> items = safeBoxRepository.findByCompany(companyId, normalizedStatus, cajaSesionFilter);
        List<SafeBoxWithdrawal> allCompany = (normalizedStatus == null && cajaSesionFilter == null)
                ? items
                : safeBoxRepository.findByCompany(companyId, null, null);

        BigDecimal totalAcumulado = safeBoxRepository.sumMontoByCompanyId(companyId);
        long pendientes = allCompany.stream()
                .filter(w -> w.syncStatus() == SafeBoxWithdrawal.SyncStatus.PENDIENTE_SYNC)
                .count();
        long errores = allCompany.stream()
                .filter(w -> w.syncStatus() == SafeBoxWithdrawal.SyncStatus.ERROR)
                .count();

        return new SafeBoxListView(
                items,
                totalAcumulado,
                pendientes,
                errores,
                externalSyncPort.isConfigured(companyId)
        );
    }

    @Override
    @Transactional
    public SafeBoxWithdrawal retryWithdrawalSync(Long retiroId) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        SafeBoxWithdrawal existing = safeBoxRepository.findByIdAndCompanyId(retiroId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "SAF_WITHDRAWAL_NOT_FOUND",
                        "Retiro de caja fuerte no encontrado: " + retiroId
                ));

        // RN-CAJ-05: Idempotencia local — si ya está SINCRONIZADO no se vuelve a enviar
        if (existing.syncStatus() == SafeBoxWithdrawal.SyncStatus.SINCRONIZADO) {
            return existing;
        }

        return syncSingleItem(existing, companyId, true);
    }

    @Override
    @Transactional
    public SyncBatchResult forceSyncPendingByCurrentCompany() {
        Long companyId = currentUserPort.getCurrentCompanyId();
        boolean configured = externalSyncPort.isConfigured(companyId);

        List<SafeBoxWithdrawal> candidates = new ArrayList<>();
        candidates.addAll(safeBoxRepository.findByCompany(
                companyId, SafeBoxWithdrawal.SyncStatus.PENDIENTE_SYNC.name(), null));
        candidates.addAll(safeBoxRepository.findByCompany(
                companyId, SafeBoxWithdrawal.SyncStatus.ERROR.name(), null));

        if (!configured) {
            return new SyncBatchResult(
                    0,
                    0,
                    candidates.size(),
                    0,
                    false,
                    "Google Sheets OAuth2 no está configurado en el entorno. Los retiros permanecen en cola local."
            );
        }

        int synced = 0;
        int pending = 0;
        int errors = 0;

        for (SafeBoxWithdrawal item : candidates) {
            SafeBoxWithdrawal updated = syncSingleItem(item, companyId, true);
            if (updated.syncStatus() == SafeBoxWithdrawal.SyncStatus.SINCRONIZADO) {
                synced++;
            } else if (updated.syncStatus() == SafeBoxWithdrawal.SyncStatus.ERROR) {
                errors++;
            } else {
                pending++;
            }
        }

        String msg = "Sincronización procesada: " + synced + " sincronizado(s), "
                + pending + " pendiente(s), " + errors + " con error.";
        return new SyncBatchResult(candidates.size(), synced, pending, errors, true, msg);
    }

    @Override
    @Transactional
    public void processPendingSyncQueue() {
        List<SafeBoxWithdrawal> pendingQueue = safeBoxRepository.findPendingForBackgroundSync(BATCH_LIMIT);
        for (SafeBoxWithdrawal item : pendingQueue) {
            if (item.syncStatus() != SafeBoxWithdrawal.SyncStatus.PENDIENTE_SYNC) {
                continue;
            }
            Long companyId = safeBoxRepository.findCompanyIdByCajaSesionId(item.cajaSesionId()).orElse(null);
            if (companyId == null || !externalSyncPort.isConfigured(companyId)) {
                continue;
            }
            syncSingleItem(item, companyId, false);
        }
    }

    private SafeBoxWithdrawal syncSingleItem(SafeBoxWithdrawal item, Long companyId, boolean manualAttempt) {
        if (item.syncStatus() == SafeBoxWithdrawal.SyncStatus.SINCRONIZADO) {
            return item;
        }

        var attempt = externalSyncPort.syncWithdrawal(new SafeBoxExternalSyncPort.WithdrawalSyncPayload(
                item.id(),
                companyId,
                item.cajaSesionId(),
                item.userId(),
                item.monto(),
                item.fechaRetiro(),
                item.observaciones()
        ));

        return switch (attempt.outcome()) {
            case SYNCED, ALREADY_PRESENT_IDEMPOTENT -> safeBoxRepository.save(new SafeBoxWithdrawal(
                    item.id(),
                    item.cajaSesionId(),
                    item.userId(),
                    item.monto(),
                    item.fechaRetiro(),
                    item.observaciones(),
                    SafeBoxWithdrawal.SyncStatus.SINCRONIZADO,
                    item.syncIntentos() + 1,
                    Instant.now()
            ));
            case NOT_CONFIGURED -> {
                if (!manualAttempt) {
                    yield item;
                }
                yield safeBoxRepository.save(new SafeBoxWithdrawal(
                        item.id(),
                        item.cajaSesionId(),
                        item.userId(),
                        item.monto(),
                        item.fechaRetiro(),
                        item.observaciones(),
                        SafeBoxWithdrawal.SyncStatus.PENDIENTE_SYNC,
                        item.syncIntentos(),
                        null
                ));
            }
            case AUTH_ERROR -> safeBoxRepository.save(new SafeBoxWithdrawal(
                    item.id(),
                    item.cajaSesionId(),
                    item.userId(),
                    item.monto(),
                    item.fechaRetiro(),
                    item.observaciones(),
                    SafeBoxWithdrawal.SyncStatus.ERROR,
                    item.syncIntentos() + 1,
                    null
            ));
            case TRANSIENT_ERROR -> {
                int nextAttempts = item.syncIntentos() + 1;
                SafeBoxWithdrawal.SyncStatus nextStatus = nextAttempts >= maxRetries
                        ? SafeBoxWithdrawal.SyncStatus.ERROR
                        : SafeBoxWithdrawal.SyncStatus.PENDIENTE_SYNC;
                yield safeBoxRepository.save(new SafeBoxWithdrawal(
                        item.id(),
                        item.cajaSesionId(),
                        item.userId(),
                        item.monto(),
                        item.fechaRetiro(),
                        item.observaciones(),
                        nextStatus,
                        nextAttempts,
                        null
                ));
            }
        };
    }

    private BigDecimal calculateLiveTheoreticalCash(CashSession session) {
        BigDecimal ingresosManuales = cashMovementRepository.sumByCajaSesionIdAndEsIngreso(session.id(), true);
        BigDecimal egresosManuales = cashMovementRepository.sumByCajaSesionIdAndEsIngreso(session.id(), false);

        return new TheoreticalCashCalculator.CashComponents(
                session.saldoInicial(),
                externalCashFlowsPort.sumVentasEfectivoByTurno(session.turnoId()),
                externalCashFlowsPort.sumAbonosFiadosEfectivoByCajaSesion(session.id()),
                ingresosManuales,
                egresosManuales,
                externalCashFlowsPort.sumRetirosCajaFuerteByCajaSesion(session.id()),
                externalCashFlowsPort.sumDevolucionesEfectivoByTurno(session.turnoId())
        ).efectivoTeorico();
    }
}
