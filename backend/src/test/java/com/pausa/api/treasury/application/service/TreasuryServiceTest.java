package com.pausa.api.treasury.application.service;

import com.pausa.api.config.domain.port.out.ConfigLookupPort;
import com.pausa.api.config.domain.port.out.ConfigValidationPort;
import com.pausa.api.shared.domain.port.out.CurrentUserPort;
import com.pausa.api.shifts.domain.port.out.ActiveShiftPort;
import com.pausa.api.treasury.domain.exception.InsufficientTheoreticalCashWarningException;
import com.pausa.api.treasury.domain.model.CashMovement;
import com.pausa.api.treasury.domain.model.CashSession;
import com.pausa.api.treasury.domain.port.in.TreasuryUseCase;
import com.pausa.api.treasury.domain.port.out.CashMovementRepositoryPort;
import com.pausa.api.treasury.domain.port.out.CashSessionRepositoryPort;
import com.pausa.api.treasury.domain.port.out.ExternalCashFlowsPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TreasuryServiceTest {

    @Mock
    private CashSessionRepositoryPort cashSessionRepository;
    @Mock
    private CashMovementRepositoryPort cashMovementRepository;
    @Mock
    private ExternalCashFlowsPort externalCashFlowsPort;
    @Mock
    private ActiveShiftPort activeShiftPort;
    @Mock
    private ConfigValidationPort configValidationPort;
    @Mock
    private ConfigLookupPort configLookupPort;
    @Mock
    private CurrentUserPort currentUserPort;

    private TreasuryService treasuryService;

    @BeforeEach
    void setUp() {
        treasuryService = new TreasuryService(
                cashSessionRepository,
                cashMovementRepository,
                externalCashFlowsPort,
                activeShiftPort,
                configValidationPort,
                configLookupPort,
                currentUserPort
        );
    }

    @Test
    void shouldEnforce_RN_CAJ_01_calculateTheoreticalCashFormula() {
        CashSession session = openSession(105L, 105L, new BigDecimal("20000.00"));
        when(cashSessionRepository.findByTurnoId(105L)).thenReturn(Optional.of(session));

        // Inicial 20000 + ventas 15000 + abonos 3000 + ingresos 2000 - egresos 5000 - retiros 10000 - devoluciones 1000 = 24000
        when(cashMovementRepository.sumByCajaSesionIdAndEsIngreso(105L, true)).thenReturn(new BigDecimal("2000.00"));
        when(cashMovementRepository.sumByCajaSesionIdAndEsIngreso(105L, false)).thenReturn(new BigDecimal("5000.00"));
        when(externalCashFlowsPort.sumVentasEfectivoByTurno(105L)).thenReturn(new BigDecimal("15000.00"));
        when(externalCashFlowsPort.sumAbonosFiadosEfectivoByCajaSesion(105L)).thenReturn(new BigDecimal("3000.00"));
        when(externalCashFlowsPort.sumRetirosCajaFuerteByCajaSesion(105L)).thenReturn(new BigDecimal("10000.00"));
        when(externalCashFlowsPort.sumDevolucionesEfectivoByTurno(105L)).thenReturn(new BigDecimal("1000.00"));
        when(cashSessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // Cierre cuadrado con $24.000 -> estado CERRADA (RN-CAJ-04)
        var closedExact = treasuryService.closeCashSession(105L, new BigDecimal("24000.00"), null);
        assertThat(closedExact.saldoFinalTeorico()).isEqualByComparingTo("24000.00");
        assertThat(closedExact.diferencia()).isEqualByComparingTo("0.00");
        assertThat(closedExact.estado()).isEqualTo("CERRADA");

        // Cierre con diferencia ($23.500 vs $24.000) -> estado DESCUADRADA (RN-CAJ-04)
        var closedDiff = treasuryService.closeCashSession(105L, new BigDecimal("23500.00"), Map.of("1000", 23));
        assertThat(closedDiff.diferencia()).isEqualByComparingTo("-500.00");
        assertThat(closedDiff.estado()).isEqualTo("DESCUADRADA");
    }

    @Test
    void shouldEnforce_RN_CAJ_02_and_RN_CAJ_03_warnWhenExpenseExceedsCashAndAllowOverrideWithOptionalMotivo() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(currentUserPort.getCurrentUserId()).thenReturn(1L);
        when(activeShiftPort.requireOpenShift(1L, 1L))
                .thenReturn(new ActiveShiftPort.ActiveShiftInfo(105L, 1L, 1L, 21L, Instant.now()));

        CashSession session = openSession(105L, 105L, new BigDecimal("10000.00"));
        when(cashSessionRepository.findByTurnoId(105L)).thenReturn(Optional.of(session));
        when(cashMovementRepository.sumByCajaSesionIdAndEsIngreso(105L, true)).thenReturn(BigDecimal.ZERO);
        when(cashMovementRepository.sumByCajaSesionIdAndEsIngreso(105L, false)).thenReturn(BigDecimal.ZERO);
        when(externalCashFlowsPort.sumVentasEfectivoByTurno(105L)).thenReturn(BigDecimal.ZERO);
        when(externalCashFlowsPort.sumAbonosFiadosEfectivoByCajaSesion(105L)).thenReturn(BigDecimal.ZERO);
        when(externalCashFlowsPort.sumRetirosCajaFuerteByCajaSesion(105L)).thenReturn(BigDecimal.ZERO);
        when(externalCashFlowsPort.sumDevolucionesEfectivoByTurno(105L)).thenReturn(BigDecimal.ZERO);

        // 1) confirmarSinSaldo = false -> lanza advertencia 409 (RN-CAJ-02)
        var unconfirmedCmd = new TreasuryUseCase.RegisterMovementCommand(
                false, new BigDecimal("15000.00"), "Pago proveedor panificados",
                "PROVEEDOR", null, "FAC-001", null, false
        );

        assertThatThrownBy(() -> treasuryService.registerMovement(unconfirmedCmd))
                .isInstanceOf(InsufficientTheoreticalCashWarningException.class)
                .hasMessageContaining("Confirmar igual".toLowerCase().substring(0, 9));
        verify(cashMovementRepository, never()).save(any());

        // 2) confirmarSinSaldo = true y tipoMovimientoConfigId = null (RN-CAJ-03) -> guarda ok
        when(cashMovementRepository.save(any())).thenAnswer(inv -> {
            CashMovement m = inv.getArgument(0);
            return new CashMovement(
                    55L, m.cajaSesionId(), m.userId(), m.tipoMovimientoConfigId(),
                    m.destino(), m.esIngreso(), m.monto(), m.descripcion(),
                    m.referenciaExterna(), m.comprobanteUrl(), m.fechaMovimiento()
            );
        });

        var confirmedCmd = new TreasuryUseCase.RegisterMovementCommand(
                false, new BigDecimal("15000.00"), "Pago proveedor panificados",
                "PROVEEDOR", null, "FAC-001", null, true
        );
        var created = treasuryService.registerMovement(confirmedCmd);

        assertThat(created.movement().id()).isEqualTo(55L);
        assertThat(created.movement().tipoMovimientoConfigId()).isNull();
        verifyNoInteractions(configValidationPort);
    }

    @Test
    void listMovements_shouldDelegateWithJwtCompanyIdAndNormalizePagination() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(7L);
        var filter = new TreasuryUseCase.MovementSearchFilter(
                null, 50L, null, null, "INGRESO", true, "Caja Local", null, 20L, "cambio"
        );
        var expected = new TreasuryUseCase.PagedMovementsView(
                java.util.List.of(), 0, 100, 0L, 0,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO
        );
        when(cashMovementRepository.searchMovements(7L, filter, 0, 100)).thenReturn(expected);

        var result = treasuryService.listMovements(filter, -3, 250);

        assertThat(result).isSameAs(expected);
        verify(cashMovementRepository).searchMovements(7L, filter, 0, 100);
    }

    private CashSession openSession(Long id, Long turnoId, BigDecimal saldoInicial) {
        return new CashSession(
                id, 1L, turnoId, 1L, Instant.now(), saldoInicial,
                null, null, null, null, null, CashSession.CashSessionStatus.ABIERTA
        );
    }
}
