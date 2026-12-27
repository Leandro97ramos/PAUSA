package com.pausa.api.shifts.application.service;

import com.pausa.api.auth.domain.port.out.EmployeeRepositoryPort;
import com.pausa.api.auth.domain.port.out.UserRepositoryPort;
import com.pausa.api.config.domain.port.out.ConfigLookupPort;
import com.pausa.api.config.domain.port.out.ConfigValidationPort;
import com.pausa.api.shared.domain.exception.ConflictException;
import com.pausa.api.shared.domain.exception.ForbiddenOperationException;
import com.pausa.api.shared.domain.port.out.CurrentUserPort;
import com.pausa.api.shifts.domain.model.Shift;
import com.pausa.api.shifts.domain.port.in.ManageShiftUseCase;
import com.pausa.api.shifts.domain.port.out.PendingShiftWarningsPort;
import com.pausa.api.shifts.domain.port.out.ShiftRepositoryPort;
import com.pausa.api.shifts.domain.port.out.ShiftTreasuryPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ShiftServiceTest {

    @Mock
    private ShiftRepositoryPort shiftRepository;
    @Mock
    private ShiftTreasuryPort shiftTreasuryPort;
    @Mock
    private ConfigValidationPort configValidationPort;
    @Mock
    private ConfigLookupPort configLookupPort;
    @Mock
    private EmployeeRepositoryPort employeeRepository;
    @Mock
    private UserRepositoryPort userRepositoryPort;
    @Mock
    private PendingShiftWarningsPort pendingShiftWarningsPort;
    @Mock
    private CurrentUserPort currentUserPort;

    private ActiveShiftQueryService activeShiftQueryService;
    private ShiftManagementService shiftManagementService;

    @BeforeEach
    void setUp() {
        activeShiftQueryService = new ActiveShiftQueryService(shiftRepository);
        shiftManagementService = new ShiftManagementService(
                shiftRepository,
                shiftTreasuryPort,
                configValidationPort,
                configLookupPort,
                employeeRepository,
                userRepositoryPort,
                pendingShiftWarningsPort,
                currentUserPort
        );
    }

    @Test
    void shouldEnforce_RN_TUR_01_rejectWhenNoOpenShift() {
        when(shiftRepository.findOpenByCompany(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> activeShiftQueryService.requireOpenShift(1L, 1L))
                .isInstanceOf(ForbiddenOperationException.class)
                .hasMessageContaining("RN-TUR-01");
    }

    @Test
    void shouldEnforce_RN_TUR_02_rejectSecondOpenShiftForSameUser() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(currentUserPort.getCurrentUserId()).thenReturn(1L);
        Shift existing = new Shift(10L, 1L, 1L, 21L, Instant.now(), null, Shift.ShiftStatus.ABIERTO, null);
        when(shiftRepository.findOpenByCompany(1L)).thenReturn(Optional.of(existing));

        var cmd = new ManageShiftUseCase.OpenShiftCommand(21L, new BigDecimal("20000.00"), null);

        assertThatThrownBy(() -> shiftManagementService.openShift(cmd))
                .isInstanceOf(ConflictException.class);
        verify(shiftTreasuryPort, never()).openCashSession(any(), any(), any(), any());
    }

    @Test
    void shouldEnforce_RN_TUR_03_openShiftAndCreate1To1CashSession() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(currentUserPort.getCurrentUserId()).thenReturn(1L);
        when(currentUserPort.getCurrentNombre()).thenReturn("Administrador");
        when(shiftRepository.findOpenByCompany(1L)).thenReturn(Optional.empty());
        when(shiftRepository.save(any())).thenAnswer(inv -> {
            Shift s = inv.getArgument(0);
            return new Shift(105L, s.companyId(), s.userId(), s.tipoTurnoConfigId(), s.fechaApertura(), null, s.estado(), s.observaciones());
        });
        when(shiftTreasuryPort.openCashSession(eq(1L), eq(105L), eq(1L), any()))
                .thenReturn(new ShiftTreasuryPort.CashSessionSnapshot(
                        105L, 105L, new BigDecimal("25000.0000"), null, null, null, "ABIERTA"
                ));
        when(configLookupPort.findDetailNameById(21L)).thenReturn(Optional.of("Mañana"));

        var result = shiftManagementService.openShift(
                new ManageShiftUseCase.OpenShiftCommand(21L, new BigDecimal("25000.00"), "Inicio normal")
        );

        assertThat(result.shift().id()).isEqualTo(105L);
        assertThat(result.cashSession().cajaSesionId()).isEqualTo(105L);
        assertThat(result.cashSession().saldoInicial()).isEqualByComparingTo("25000.00");
        verify(configValidationPort).validateDetailBelongsToHeader(21L, "TIPO_TURNO", 1L);
    }

    @Test
    void shouldEnforce_RN_TUR_05_and_RN_CAJ_04_nonRestrictiveCloseWithBillCalculator() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(currentUserPort.getCurrentUserId()).thenReturn(1L);

        Shift open = new Shift(105L, 1L, 1L, 21L, Instant.now().minusSeconds(3600), null, Shift.ShiftStatus.ABIERTO, null);
        when(shiftRepository.findOpenByCompany(1L)).thenReturn(Optional.of(open));
        when(pendingShiftWarningsPort.findPendingWarnings(1L, 105L))
                .thenReturn(List.of("Hay 2 ventas rápidas F10 pendientes de conciliar"));
        when(shiftTreasuryPort.closeCashSession(eq(105L), eq(new BigDecimal("24000.0000")), any()))
                .thenReturn(new ShiftTreasuryPort.CashSessionSnapshot(
                        105L, 105L,
                        new BigDecimal("20000.0000"),
                        new BigDecimal("25000.0000"),
                        new BigDecimal("24000.0000"),
                        new BigDecimal("-1000.0000"),
                        "DESCUADRADA"
                ));
        when(shiftRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // Desglose: 2 x $10.000 + 2 x $2.000 = $24.000
        var closeResult = shiftManagementService.closeShift(new ManageShiftUseCase.CloseShiftCommand(
                null,
                Map.of("10000", 2, "2000", 2),
                "Faltaron $1000"
        ));

        assertThat(closeResult.shift().estado()).isEqualTo(Shift.ShiftStatus.CERRADO);
        assertThat(closeResult.cashSession().estado()).isEqualTo("DESCUADRADA");
        assertThat(closeResult.advertencias()).hasSize(2);
        assertThat(closeResult.advertencias().get(0)).contains("F10 pendientes");
    }
}
