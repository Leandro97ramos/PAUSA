package com.pausa.api.shifts.application.service;

import com.pausa.api.auth.domain.model.Employee;
import com.pausa.api.auth.domain.port.out.EmployeeRepositoryPort;
import com.pausa.api.auth.domain.port.out.UserRepositoryPort;
import com.pausa.api.config.domain.port.out.ConfigLookupPort;
import com.pausa.api.config.domain.port.out.ConfigValidationPort;
import com.pausa.api.shared.domain.exception.ConflictException;
import com.pausa.api.shared.domain.port.out.CurrentUserPort;
import com.pausa.api.shared.infrastructure.adapter.in.web.GlobalExceptionHandler;
import com.pausa.api.shifts.domain.exception.ShiftValidationException;
import com.pausa.api.shifts.domain.model.BusinessDay;
import com.pausa.api.shifts.domain.model.Shift;
import com.pausa.api.shifts.domain.port.in.ManageBusinessDayUseCase;
import com.pausa.api.shifts.domain.port.out.BusinessDayRepositoryPort;
import com.pausa.api.shifts.domain.port.out.JornadaConsolidationPort;
import com.pausa.api.shifts.domain.port.out.PendingShiftWarningsPort;
import com.pausa.api.shifts.domain.port.out.ShiftRepositoryPort;
import com.pausa.api.shifts.domain.port.out.ShiftTreasuryPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BusinessDayServiceTest {

    @Mock private BusinessDayRepositoryPort businessDayRepository;
    @Mock private ShiftRepositoryPort shiftRepository;
    @Mock private ShiftTreasuryPort shiftTreasuryPort;
    @Mock private JornadaConsolidationPort consolidationPort;
    @Mock private PendingShiftWarningsPort pendingShiftWarningsPort;
    @Mock private ConfigValidationPort configValidationPort;
    @Mock private ConfigLookupPort configLookupPort;
    @Mock private EmployeeRepositoryPort employeeRepository;
    @Mock private UserRepositoryPort userRepositoryPort;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private CurrentUserPort currentUserPort;

    private BusinessDayService service;

    @BeforeEach
    void setUp() {
        service = new BusinessDayService(
                businessDayRepository,
                shiftRepository,
                shiftTreasuryPort,
                consolidationPort,
                pendingShiftWarningsPort,
                configValidationPort,
                configLookupPort,
                employeeRepository,
                userRepositoryPort,
                passwordEncoder,
                currentUserPort
        );
        lenient().when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        lenient().when(currentUserPort.getCurrentUserId()).thenReturn(10L);
        lenient().when(configLookupPort.findDetailNameById(any())).thenReturn(Optional.of("Mañana"));
        lenient().when(employeeRepository.findNamesByIds(any())).thenReturn(Map.of(20L, "Ana", 30L, "Luis"));
        lenient().when(userRepositoryPort.findNamesByIds(any())).thenReturn(Map.of(10L, "Admin Kiosco"));
    }

    @Test
    void startDay_createsJornadaFirstShiftAndCashSessionWithSeparatedEmployeeAndKioskUser() {
        Employee op = new Employee(20L, 1L, "Ana", "CAJERO", null, true);
        when(businessDayRepository.findOpenByCompanyId(1L)).thenReturn(Optional.empty());
        when(shiftRepository.findOpenByCompany(1L)).thenReturn(Optional.empty());
        when(employeeRepository.findByIdAndCompanyId(20L, 1L)).thenReturn(Optional.of(op));
        when(businessDayRepository.save(any())).thenAnswer(inv -> {
            BusinessDay d = inv.getArgument(0);
            return new BusinessDay(100L, d.companyId(), d.abiertaPorUserId(), d.cerradaPorUserId(),
                    d.abiertaPorEmpleadoId(), d.cerradaPorEmpleadoId(),
                    d.fechaApertura(), d.fechaCierre(), d.fondoInicial(), d.saldoFinalConsolidado(), d.estado(), d.observaciones());
        });
        when(shiftRepository.save(any())).thenAnswer(inv -> {
            Shift s = inv.getArgument(0);
            return new Shift(200L, s.companyId(), s.userId(), s.empleadoId(), s.tipoTurnoConfigId(), s.jornadaId(),
                    s.turnoAnteriorId(), s.saldoHeredado(), s.fechaApertura(), s.fechaCierre(), s.estado(), s.observaciones());
        });
        when(shiftTreasuryPort.openCashSession(eq(1L), eq(200L), eq(10L), any()))
                .thenReturn(new ShiftTreasuryPort.CashSessionSnapshot(300L, 200L, new BigDecimal("5000.0000"), null, null, null, "ABIERTA"));

        var result = service.startDay(new ManageBusinessDayUseCase.StartDayCommand(
                1L, 20L, null, new BigDecimal("5000.00"), "Inicio normal"
        ));

        assertNotNull(result.jornada());
        assertEquals(100L, result.jornada().id());
        assertEquals(10L, result.jornada().abiertaPorUserId());
        assertEquals(20L, result.jornada().abiertaPorEmpleadoId());
        assertEquals(10L, result.turnoActivo().shift().userId());
        assertEquals(20L, result.turnoActivo().shift().empleadoId());
        assertEquals("Ana", result.turnoActivo().usuarioNombre());
        verify(shiftTreasuryPort).openCashSession(eq(1L), eq(200L), eq(10L), eq(new BigDecimal("5000.0000")));
    }

    @Test
    void startDay_throwsConflictWhenDayAlreadyOpen() {
        BusinessDay open = new BusinessDay(100L, 1L, 10L, null, 20L, null, Instant.now(), null, BigDecimal.ZERO, null, BusinessDay.BusinessDayStatus.ABIERTA, null);
        when(businessDayRepository.findOpenByCompanyId(1L)).thenReturn(Optional.of(open));

        assertThrows(ConflictException.class, () -> service.startDay(
                new ManageBusinessDayUseCase.StartDayCommand(1L, 20L, null, BigDecimal.ZERO, null)
        ));
    }

    @Test
    void handover_migratesCashExactAndKeepsSameJornadaIdAcrossMidnight() {
        Instant beforeMidnight = Instant.parse("2026-12-26T23:55:00Z");
        Shift outgoing = new Shift(200L, 1L, 10L, 20L, 1L, 100L, null, null, beforeMidnight, null, Shift.ShiftStatus.ABIERTO, null);
        Employee incomingWithPin = new Employee(30L, 1L, "Luis", "CAJERO", "pinHash", true);

        when(shiftRepository.findOpenByCompany(1L)).thenReturn(Optional.of(outgoing));
        when(employeeRepository.findByIdAndCompanyId(30L, 1L)).thenReturn(Optional.of(incomingWithPin));
        when(passwordEncoder.matches("1234", "pinHash")).thenReturn(true);
        when(consolidationPort.countPendingQuickSales(1L)).thenReturn(2L);
        when(consolidationPort.countPendingSafeBoxSyncs(1L)).thenReturn(1L);
        when(pendingShiftWarningsPort.findPendingWarnings(1L, 200L)).thenReturn(List.of("Hay 2 artículo(s) rápido(s) F10 en estado EN_ESPERA."));

        BigDecimal declared = new BigDecimal("18500.0000");
        when(shiftTreasuryPort.closeCashSession(eq(200L), eq(declared), any()))
                .thenReturn(new ShiftTreasuryPort.CashSessionSnapshot(300L, 200L, new BigDecimal("5000.0000"), declared, declared, BigDecimal.ZERO, "CERRADA"));
        when(shiftRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
        when(shiftRepository.save(any())).thenAnswer(inv -> {
            Shift s = inv.getArgument(0);
            Long id = s.id() != null ? s.id() : 201L;
            return new Shift(id, s.companyId(), s.userId(), s.empleadoId(), s.tipoTurnoConfigId(), s.jornadaId(),
                    s.turnoAnteriorId(), s.saldoHeredado(), s.fechaApertura(), s.fechaCierre(), s.estado(), s.observaciones());
        });
        when(shiftTreasuryPort.openCashSession(eq(1L), eq(201L), eq(10L), eq(declared)))
                .thenReturn(new ShiftTreasuryPort.CashSessionSnapshot(301L, 201L, declared, null, null, null, "ABIERTA"));

        var res = service.handover(new ManageBusinessDayUseCase.HandoverCommand(
                new BigDecimal("18500"),
                null,
                "Paso de turno",
                3L,
                30L,
                "1234",
                true,
                null
        ));

        InOrder order = inOrder(shiftTreasuryPort, shiftRepository);
        order.verify(shiftTreasuryPort).closeCashSession(eq(200L), eq(declared), any());
        order.verify(shiftRepository).saveAndFlush(argThat(s -> s.id().equals(200L) && s.estado() == Shift.ShiftStatus.CERRADO));
        order.verify(shiftRepository).save(argThat(s -> s.id() == null && s.estado() == Shift.ShiftStatus.ABIERTO));
        order.verify(shiftTreasuryPort).openCashSession(1L, 201L, 10L, declared);

        assertEquals(Shift.ShiftStatus.CERRADO, res.turnoSaliente().estado());
        assertEquals(100L, res.turnoEntrante().shift().jornadaId());
        assertEquals(200L, res.turnoEntrante().shift().turnoAnteriorId());
        assertEquals(declared, res.turnoEntrante().shift().saldoHeredado());
        assertEquals(10L, res.turnoEntrante().shift().userId());
        assertEquals(30L, res.turnoEntrante().shift().empleadoId());
        assertEquals("Luis", res.turnoEntrante().usuarioNombre());
        assertEquals(2L, res.pendientesArticulosRapidos());
        assertEquals(1L, res.pendientesRetirosSync());
        verify(shiftTreasuryPort).openCashSession(1L, 201L, 10L, declared);
    }

    @Test
    void handover_rejectsWrongPinWith400InvalidPin() {
        Shift outgoing = new Shift(200L, 1L, 10L, 20L, 1L, 100L, null, null, Instant.now(), null, Shift.ShiftStatus.ABIERTO, null);
        Employee incomingWithPin = new Employee(30L, 1L, "Luis", "CAJERO", "pinHash", true);

        when(shiftRepository.findOpenByCompany(1L)).thenReturn(Optional.of(outgoing));
        when(employeeRepository.findByIdAndCompanyId(30L, 1L)).thenReturn(Optional.of(incomingWithPin));
        when(passwordEncoder.matches("9999", "pinHash")).thenReturn(false);

        ShiftValidationException ex = assertThrows(ShiftValidationException.class, () -> service.handover(
                new ManageBusinessDayUseCase.HandoverCommand(
                        new BigDecimal("1000"), null, null, 2L, 30L, "9999", true, null
                )
        ));
        assertEquals("INVALID_PIN", ex.getCode());
        var httpResponse = new GlobalExceptionHandler().handleShiftValidation(ex);
        assertEquals(400, httpResponse.getStatusCode().value());
        verify(shiftTreasuryPort, never()).closeCashSession(any(), any(), any());
    }

    @Test
    void handover_allowsNoPinWhenEmployeeHasNoPinConfigured() {
        Shift outgoing = new Shift(200L, 1L, 10L, 20L, 1L, 100L, null, null, Instant.now(), null, Shift.ShiftStatus.ABIERTO, null);
        Employee incomingNoPin = new Employee(30L, 1L, "Luis", "CAJERO", null, true);

        when(shiftRepository.findOpenByCompany(1L)).thenReturn(Optional.of(outgoing));
        when(employeeRepository.findByIdAndCompanyId(30L, 1L)).thenReturn(Optional.of(incomingNoPin));
        when(pendingShiftWarningsPort.findPendingWarnings(1L, 200L)).thenReturn(List.of());
        when(shiftTreasuryPort.closeCashSession(eq(200L), any(), any()))
                .thenReturn(new ShiftTreasuryPort.CashSessionSnapshot(300L, 200L, BigDecimal.ZERO, BigDecimal.TEN, BigDecimal.TEN, BigDecimal.ZERO, "CERRADA"));
        when(shiftRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
        when(shiftRepository.save(any())).thenAnswer(inv -> {
            Shift s = inv.getArgument(0);
            return new Shift(s.id() != null ? s.id() : 201L, s.companyId(), s.userId(), s.empleadoId(), s.tipoTurnoConfigId(),
                    s.jornadaId(), s.turnoAnteriorId(), s.saldoHeredado(), s.fechaApertura(), s.fechaCierre(), s.estado(), s.observaciones());
        });
        when(shiftTreasuryPort.openCashSession(eq(1L), eq(201L), eq(10L), any()))
                .thenReturn(new ShiftTreasuryPort.CashSessionSnapshot(301L, 201L, BigDecimal.TEN, null, null, null, "ABIERTA"));

        var res = service.handover(new ManageBusinessDayUseCase.HandoverCommand(
                new BigDecimal("10"), null, null, 2L, 30L, null, true, null
        ));
        assertEquals(30L, res.turnoEntrante().shift().empleadoId());
        assertEquals(10L, res.turnoEntrante().shift().userId());
    }

    @Test
    void endDay_consolidatesMultipleShiftsAcrossSameJornada() {
        BusinessDay openDay = new BusinessDay(100L, 1L, 10L, null, 20L, null, Instant.parse("2026-12-26T08:00:00Z"), null,
                new BigDecimal("5000.0000"), null, BusinessDay.BusinessDayStatus.ABIERTA, null);
        Shift s1 = new Shift(200L, 1L, 10L, 20L, 1L, 100L, null, null,
                Instant.parse("2026-12-26T08:00:00Z"), Instant.parse("2026-12-26T16:00:00Z"), Shift.ShiftStatus.CERRADO, null);
        Shift s2 = new Shift(201L, 1L, 10L, 30L, 2L, 100L, 200L, new BigDecimal("12000.0000"),
                Instant.parse("2026-12-26T16:00:00Z"), null, Shift.ShiftStatus.ABIERTO, null);

        when(businessDayRepository.findOpenByCompanyId(1L)).thenReturn(Optional.of(openDay));
        when(shiftRepository.findOpenByCompany(1L)).thenReturn(Optional.of(s2));
        when(shiftTreasuryPort.closeCashSession(eq(201L), eq(new BigDecimal("25000.0000")), any()))
                .thenReturn(new ShiftTreasuryPort.CashSessionSnapshot(301L, 201L, new BigDecimal("12000.0000"),
                        new BigDecimal("25200.0000"), new BigDecimal("25000.0000"), new BigDecimal("-200.0000"), "DESCUADRADA"));
        when(shiftRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(shiftRepository.findAllByJornadaIdOrderByFechaAperturaAsc(100L)).thenReturn(List.of(s1, s2));
        when(shiftTreasuryPort.findByTurnoId(200L)).thenReturn(Optional.of(
                new ShiftTreasuryPort.CashSessionSnapshot(300L, 200L, new BigDecimal("5000.0000"),
                        new BigDecimal("11900.0000"), new BigDecimal("12000.0000"), new BigDecimal("100.0000"), "DESCUADRADA")));
        when(shiftTreasuryPort.findByTurnoId(201L)).thenReturn(Optional.of(
                new ShiftTreasuryPort.CashSessionSnapshot(301L, 201L, new BigDecimal("12000.0000"),
                        new BigDecimal("25200.0000"), new BigDecimal("25000.0000"), new BigDecimal("-200.0000"), "DESCUADRADA")));
        when(businessDayRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(consolidationPort.calculateMetrics(eq(1L), eq(List.of(200L, 201L)))).thenReturn(
                new JornadaConsolidationPort.JornadaMetrics(
                        List.of(new JornadaConsolidationPort.PaymentMethodTotal("EFECTIVO", "Efectivo", new BigDecimal("20000.0000"))),
                        new BigDecimal("1000.0000"),
                        new BigDecimal("500.0000"),
                        new BigDecimal("3000.0000"),
                        0L,
                        0L
                ));

        var summary = service.endDay(new ManageBusinessDayUseCase.EndDayCommand(
                new BigDecimal("25000"), null, "Cierre Z"
        ));

        ArgumentCaptor<BusinessDay> captor = ArgumentCaptor.forClass(BusinessDay.class);
        verify(businessDayRepository).save(captor.capture());
        assertEquals(BusinessDay.BusinessDayStatus.CERRADA, captor.getValue().estado());
        assertEquals(30L, captor.getValue().cerradaPorEmpleadoId());
        assertEquals(new BigDecimal("25000.0000"), captor.getValue().saldoFinalConsolidado());
        assertEquals(2, summary.turnos().size());
        assertEquals("Ana", summary.abiertaPorNombre());
        assertEquals("Luis", summary.cerradaPorNombre());
        assertEquals(new BigDecimal("-100.0000"), summary.diferenciaAcumulada());
        assertEquals(new BigDecimal("3000.0000"), summary.totalRetirosCajaFuerte());
    }

    @Test
    void listBusinessDays_filtersByEstadoEmpleadoAndSoloConDiferencia() {
        BusinessDay openExact = new BusinessDay(101L, 1L, 10L, null, 20L, null,
                Instant.parse("2026-12-27T08:00:00Z"), null, new BigDecimal("1000.0000"), null,
                BusinessDay.BusinessDayStatus.ABIERTA, null);
        BusinessDay closedWithDiff = new BusinessDay(100L, 1L, 10L, 10L, 20L, 30L,
                Instant.parse("2026-12-26T08:00:00Z"), Instant.parse("2026-12-26T22:00:00Z"),
                new BigDecimal("1000.0000"), new BigDecimal("950.0000"),
                BusinessDay.BusinessDayStatus.CERRADA, null);

        Shift sOpen = new Shift(201L, 1L, 10L, 20L, 1L, 101L, null, null,
                Instant.parse("2026-12-27T08:00:00Z"), null, Shift.ShiftStatus.ABIERTO, null);
        Shift sClosed = new Shift(200L, 1L, 10L, 30L, 1L, 100L, null, null,
                Instant.parse("2026-12-26T08:00:00Z"), Instant.parse("2026-12-26T22:00:00Z"), Shift.ShiftStatus.CERRADO, null);

        when(businessDayRepository.findAllByCompanyIdOrderByFechaAperturaDesc(1L))
                .thenReturn(List.of(openExact, closedWithDiff));
        lenient().when(shiftRepository.findAllByJornadaIdOrderByFechaAperturaAsc(101L)).thenReturn(List.of(sOpen));
        lenient().when(shiftRepository.findAllByJornadaIdOrderByFechaAperturaAsc(100L)).thenReturn(List.of(sClosed));
        lenient().when(shiftTreasuryPort.findByTurnoId(201L)).thenReturn(Optional.of(
                new ShiftTreasuryPort.CashSessionSnapshot(301L, 201L, new BigDecimal("1000"), new BigDecimal("1000"), new BigDecimal("1000"), BigDecimal.ZERO, "ABIERTA")));
        lenient().when(shiftTreasuryPort.findByTurnoId(200L)).thenReturn(Optional.of(
                new ShiftTreasuryPort.CashSessionSnapshot(300L, 200L, new BigDecimal("1000"), new BigDecimal("1000"), new BigDecimal("950"), new BigDecimal("-50"), "DESCUADRADA")));
        lenient().when(consolidationPort.calculateMetrics(eq(1L), any())).thenReturn(
                new JornadaConsolidationPort.JornadaMetrics(List.of(), BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, 0L, 0L));

        // Filtro estado ABIERTA
        var onlyOpen = service.listBusinessDays(new ManageBusinessDayUseCase.BusinessDaySearchFilter(
                null, null, "ABIERTA", null, null, null, false));
        assertEquals(1, onlyOpen.size());
        assertEquals(101L, onlyOpen.get(0).jornada().id());

        // Filtro empleadoId = 30L
        var onlyEmp30 = service.listBusinessDays(new ManageBusinessDayUseCase.BusinessDaySearchFilter(
                null, null, null, 30L, null, null, false));
        assertEquals(1, onlyEmp30.size());
        assertEquals(100L, onlyEmp30.get(0).jornada().id());

        // Filtro soloConDiferencia = true
        var onlyDiff = service.listBusinessDays(new ManageBusinessDayUseCase.BusinessDaySearchFilter(
                null, null, null, null, null, null, true));
        assertEquals(1, onlyDiff.size());
        assertEquals(100L, onlyDiff.get(0).jornada().id());

        // Filtro por turnoId = 201L
        var onlyShift201 = service.listBusinessDays(new ManageBusinessDayUseCase.BusinessDaySearchFilter(
                null, 201L, null, null, null, null, false));
        assertEquals(1, onlyShift201.size());
        assertEquals(101L, onlyShift201.get(0).jornada().id());
    }
}
