package com.pausa.api.treasury.application.service;

import com.pausa.api.shared.domain.port.out.CurrentUserPort;
import com.pausa.api.shifts.domain.port.out.ActiveShiftPort;
import com.pausa.api.treasury.domain.exception.InsufficientTheoreticalCashWarningException;
import com.pausa.api.treasury.domain.model.CashSession;
import com.pausa.api.treasury.domain.model.SafeBoxWithdrawal;
import com.pausa.api.treasury.domain.port.in.SafeBoxUseCase;
import com.pausa.api.treasury.domain.port.out.CashMovementRepositoryPort;
import com.pausa.api.treasury.domain.port.out.CashSessionRepositoryPort;
import com.pausa.api.treasury.domain.port.out.ExternalCashFlowsPort;
import com.pausa.api.treasury.domain.port.out.SafeBoxExternalSyncPort;
import com.pausa.api.treasury.domain.port.out.SafeBoxWithdrawalRepositoryPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SafeBoxServiceTest {

    @Mock
    private SafeBoxWithdrawalRepositoryPort safeBoxRepository;
    @Mock
    private SafeBoxExternalSyncPort externalSyncPort;
    @Mock
    private CashSessionRepositoryPort cashSessionRepository;
    @Mock
    private CashMovementRepositoryPort cashMovementRepository;
    @Mock
    private ExternalCashFlowsPort externalCashFlowsPort;
    @Mock
    private ActiveShiftPort activeShiftPort;
    @Mock
    private CurrentUserPort currentUserPort;

    private SafeBoxService safeBoxService;

    @BeforeEach
    void setUp() {
        safeBoxService = new SafeBoxService(
                safeBoxRepository,
                externalSyncPort,
                cashSessionRepository,
                cashMovementRepository,
                externalCashFlowsPort,
                activeShiftPort,
                currentUserPort,
                3 // maxRetries
        );
    }

    @Test
    void shouldEnforce_RN_CAJ_02_and_RN_CAJ_05_warnWhenWithdrawalExceedsCashAndPersistPendienteSyncOnConfirm() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(currentUserPort.getCurrentUserId()).thenReturn(1L);
        when(activeShiftPort.requireOpenShift(1L, 1L))
                .thenReturn(new ActiveShiftPort.ActiveShiftInfo(105L, 1L, 1L, 21L, Instant.now()));

        CashSession session = new CashSession(
                205L, 1L, 105L, 1L, Instant.now(), new BigDecimal("20000.00"),
                null, null, null, null, null, CashSession.CashSessionStatus.ABIERTA
        );
        when(cashSessionRepository.findByTurnoId(105L)).thenReturn(Optional.of(session));
        when(cashMovementRepository.sumByCajaSesionIdAndEsIngreso(205L, true)).thenReturn(BigDecimal.ZERO);
        when(cashMovementRepository.sumByCajaSesionIdAndEsIngreso(205L, false)).thenReturn(BigDecimal.ZERO);
        when(externalCashFlowsPort.sumVentasEfectivoByTurno(105L)).thenReturn(new BigDecimal("10000.00"));
        when(externalCashFlowsPort.sumAbonosFiadosEfectivoByCajaSesion(205L)).thenReturn(BigDecimal.ZERO);
        when(externalCashFlowsPort.sumRetirosCajaFuerteByCajaSesion(205L)).thenReturn(new BigDecimal("5000.00"));
        when(externalCashFlowsPort.sumDevolucionesEfectivoByTurno(105L)).thenReturn(BigDecimal.ZERO);

        // Efectivo teórico actual = 20000 + 10000 - 5000 = 25000
        // 1) Retiro de 30000 sin confirmar -> lanza advertencia 409 (RN-CAJ-02)
        var unconfirmed = new SafeBoxUseCase.RegisterSafeBoxWithdrawalCommand(
                new BigDecimal("30000.00"), "Retiro tarde", false
        );
        assertThatThrownBy(() -> safeBoxService.registerWithdrawal(unconfirmed))
                .isInstanceOf(InsufficientTheoreticalCashWarningException.class);
        verify(safeBoxRepository, never()).save(any());

        // 2) Confirmado con "Confirmar igual" -> guarda localmente con PENDIENTE_SYNC y sync_intentos = 0
        when(safeBoxRepository.save(any())).thenAnswer(inv -> {
            SafeBoxWithdrawal w = inv.getArgument(0);
            return new SafeBoxWithdrawal(
                    12L, w.cajaSesionId(), w.userId(), w.monto(), w.fechaRetiro(),
                    w.observaciones(), w.syncStatus(), w.syncIntentos(), w.fechaSincronizacion()
            );
        });

        SafeBoxWithdrawal created = safeBoxService.registerWithdrawal(
                new SafeBoxUseCase.RegisterSafeBoxWithdrawalCommand(
                        new BigDecimal("30000.00"), "Retiro tarde confirmado", true
                )
        );

        assertThat(created.id()).isEqualTo(12L);
        assertThat(created.syncStatus()).isEqualTo(SafeBoxWithdrawal.SyncStatus.PENDIENTE_SYNC);
        assertThat(created.syncIntentos()).isZero();
        assertThat(created.fechaSincronizacion()).isNull();
    }

    @Test
    void shouldEnforce_RN_CAJ_05_idempotentSyncAndRetryTransitions() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);

        // 1) Si ya está SINCRONIZADO, el reintento manual es idempotente y NO vuelve a llamar a Google Sheets
        SafeBoxWithdrawal alreadySynced = new SafeBoxWithdrawal(
                12L, 205L, 1L, new BigDecimal("50000.00"), Instant.now(), "OK",
                SafeBoxWithdrawal.SyncStatus.SINCRONIZADO, 1, Instant.now()
        );
        when(safeBoxRepository.findByIdAndCompanyId(12L, 1L)).thenReturn(Optional.of(alreadySynced));

        SafeBoxWithdrawal noop = safeBoxService.retryWithdrawalSync(12L);
        assertThat(noop.syncStatus()).isEqualTo(SafeBoxWithdrawal.SyncStatus.SINCRONIZADO);
        verifyNoInteractions(externalSyncPort);

        // 2) El scheduler procesa PENDIENTE_SYNC: si la fila ya existía por retiro_id (ALREADY_PRESENT_IDEMPOTENT),
        //    lo marca como SINCRONIZADO sin duplicar.
        SafeBoxWithdrawal pending = new SafeBoxWithdrawal(
                13L, 205L, 1L, new BigDecimal("25000.00"), Instant.now(), "Retiro #13",
                SafeBoxWithdrawal.SyncStatus.PENDIENTE_SYNC, 1, null
        );
        when(safeBoxRepository.findPendingForBackgroundSync(anyInt())).thenReturn(List.of(pending));
        when(safeBoxRepository.findCompanyIdByCajaSesionId(205L)).thenReturn(Optional.of(1L));
        when(externalSyncPort.isConfigured(1L)).thenReturn(true);
        when(externalSyncPort.syncWithdrawal(any())).thenReturn(new SafeBoxExternalSyncPort.SyncAttempt(
                SafeBoxExternalSyncPort.SyncOutcome.ALREADY_PRESENT_IDEMPOTENT,
                "Ya estaba en columna A"
        ));
        when(safeBoxRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        safeBoxService.processPendingSyncQueue();

        verify(safeBoxRepository).save(argThat(saved ->
                saved.id().equals(13L)
                        && saved.syncStatus() == SafeBoxWithdrawal.SyncStatus.SINCRONIZADO
                        && saved.syncIntentos() == 2
                        && saved.fechaSincronizacion() != null
        ));

        // 3) Si falla transitoriamente y alcanza maxRetries (3), pasa a ERROR
        SafeBoxWithdrawal failingAttempt2 = new SafeBoxWithdrawal(
                14L, 205L, 1L, new BigDecimal("15000.00"), Instant.now(), "Corte de red",
                SafeBoxWithdrawal.SyncStatus.PENDIENTE_SYNC, 2, null
        );
        when(safeBoxRepository.findByIdAndCompanyId(14L, 1L)).thenReturn(Optional.of(failingAttempt2));
        when(externalSyncPort.syncWithdrawal(any())).thenReturn(new SafeBoxExternalSyncPort.SyncAttempt(
                SafeBoxExternalSyncPort.SyncOutcome.TRANSIENT_ERROR,
                "Timeout"
        ));

        SafeBoxWithdrawal markedError = safeBoxService.retryWithdrawalSync(14L);
        assertThat(markedError.syncStatus()).isEqualTo(SafeBoxWithdrawal.SyncStatus.ERROR);
        assertThat(markedError.syncIntentos()).isEqualTo(3);
    }
}
