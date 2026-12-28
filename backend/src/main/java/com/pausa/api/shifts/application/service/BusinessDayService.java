package com.pausa.api.shifts.application.service;

import com.pausa.api.auth.domain.model.Employee;
import com.pausa.api.auth.domain.port.out.EmployeeRepositoryPort;
import com.pausa.api.auth.domain.port.out.UserRepositoryPort;
import com.pausa.api.config.domain.port.out.ConfigLookupPort;
import com.pausa.api.config.domain.port.out.ConfigValidationPort;
import com.pausa.api.shared.domain.exception.ConflictException;
import com.pausa.api.shared.domain.exception.ResourceNotFoundException;
import com.pausa.api.shared.domain.port.out.CurrentUserPort;
import com.pausa.api.shifts.domain.exception.ShiftValidationException;
import com.pausa.api.shifts.domain.model.BusinessDay;
import com.pausa.api.shifts.domain.model.Shift;
import com.pausa.api.shifts.domain.port.in.ManageBusinessDayUseCase;
import com.pausa.api.shifts.domain.port.in.ManageShiftUseCase;
import com.pausa.api.shifts.domain.port.out.BusinessDayRepositoryPort;
import com.pausa.api.shifts.domain.port.out.JornadaConsolidationPort;
import com.pausa.api.shifts.domain.port.out.PendingShiftWarningsPort;
import com.pausa.api.shifts.domain.port.out.ShiftRepositoryPort;
import com.pausa.api.shifts.domain.port.out.ShiftTreasuryPort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class BusinessDayService implements ManageBusinessDayUseCase {

    private static final String HEADER_TIPO_TURNO = "TIPO_TURNO";

    private final BusinessDayRepositoryPort businessDayRepository;
    private final ShiftRepositoryPort shiftRepository;
    private final ShiftTreasuryPort shiftTreasuryPort;
    private final JornadaConsolidationPort consolidationPort;
    private final PendingShiftWarningsPort pendingShiftWarningsPort;
    private final ConfigValidationPort configValidationPort;
    private final ConfigLookupPort configLookupPort;
    private final EmployeeRepositoryPort employeeRepository;
    private final UserRepositoryPort userRepositoryPort;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUserPort currentUserPort;

    public BusinessDayService(
            BusinessDayRepositoryPort businessDayRepository,
            ShiftRepositoryPort shiftRepository,
            ShiftTreasuryPort shiftTreasuryPort,
            JornadaConsolidationPort consolidationPort,
            PendingShiftWarningsPort pendingShiftWarningsPort,
            ConfigValidationPort configValidationPort,
            ConfigLookupPort configLookupPort,
            EmployeeRepositoryPort employeeRepository,
            UserRepositoryPort userRepositoryPort,
            PasswordEncoder passwordEncoder,
            CurrentUserPort currentUserPort
    ) {
        this.businessDayRepository = businessDayRepository;
        this.shiftRepository = shiftRepository;
        this.shiftTreasuryPort = shiftTreasuryPort;
        this.consolidationPort = consolidationPort;
        this.pendingShiftWarningsPort = pendingShiftWarningsPort;
        this.configValidationPort = configValidationPort;
        this.configLookupPort = configLookupPort;
        this.employeeRepository = employeeRepository;
        this.userRepositoryPort = userRepositoryPort;
        this.passwordEncoder = passwordEncoder;
        this.currentUserPort = currentUserPort;
    }

    @Override
    @Transactional
    public CurrentDayView startDay(StartDayCommand command) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        Long sessionUserId = currentUserPort.getCurrentUserId();

        if (businessDayRepository.findOpenByCompanyId(companyId).isPresent()) {
            throw new ConflictException(
                    "JOR_ALREADY_OPEN",
                    "Ya existe una jornada comercial ABIERTA para esta sucursal. Debés terminarla antes de iniciar un nuevo día."
            );
        }
        if (shiftRepository.findOpenByCompany(companyId).isPresent()) {
            throw new ConflictException(
                    "TUR_ALREADY_OPEN",
                    "Ya existe un turno ABIERTO en esta sucursal. Debés cerrarlo antes de iniciar una nueva jornada."
            );
        }

        configValidationPort.validateDetailBelongsToHeader(command.tipoTurnoConfigId(), HEADER_TIPO_TURNO, companyId);

        BigDecimal fondoInicial = command.fondoInicial() != null
                ? command.fondoInicial().setScale(4, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        if (fondoInicial.compareTo(BigDecimal.ZERO) < 0) {
            throw new ShiftValidationException("JOR_NEGATIVE_INITIAL_FUND", "El fondo inicial no puede ser negativo");
        }

        if (command.empleadoId() == null) {
            throw new ShiftValidationException("TUR_EMPLOYEE_REQUIRED", "Debe seleccionar un empleado operador");
        }
        Employee operator = resolveAndValidateEmployeePin(companyId, command.empleadoId(), command.pinRapido());

        Instant now = Instant.now();
        BusinessDay jornada = businessDayRepository.save(new BusinessDay(
                null,
                companyId,
                sessionUserId,
                null,
                operator.id(),
                null,
                now,
                null,
                fondoInicial,
                null,
                BusinessDay.BusinessDayStatus.ABIERTA,
                trimToNull(command.observaciones())
        ));

        Shift shift = shiftRepository.save(new Shift(
                null,
                companyId,
                sessionUserId,
                operator.id(),
                command.tipoTurnoConfigId(),
                jornada.id(),
                null,
                null,
                now,
                null,
                Shift.ShiftStatus.ABIERTO,
                trimToNull(command.observaciones())
        ));

        var cashSession = shiftTreasuryPort.openCashSession(companyId, shift.id(), sessionUserId, fondoInicial);
        String tipoNombre = configLookupPort.findDetailNameById(shift.tipoTurnoConfigId()).orElse("Turno");

        var activeView = new ManageShiftUseCase.ActiveShiftView(
                shift,
                operator.nombre(),
                tipoNombre,
                shift.formatElapsedHours(now),
                cashSession
        );

        return new CurrentDayView(jornada, activeView, findLatestClosedBalance(companyId));
    }

    @Override
    public CurrentDayView getCurrentDay() {
        Long companyId = currentUserPort.getCurrentCompanyId();
        Instant now = Instant.now();
        BigDecimal ultimoSaldo = findLatestClosedBalance(companyId);

        Optional<BusinessDay> openDayOpt = businessDayRepository.findOpenByCompanyId(companyId);
        Optional<Shift> openShiftOpt = shiftRepository.findOpenByCompany(companyId);

        ManageShiftUseCase.ActiveShiftView activeShiftView = openShiftOpt.map(shift -> buildActiveShiftView(shift, now)).orElse(null);
        return new CurrentDayView(openDayOpt.orElse(null), activeShiftView, ultimoSaldo);
    }

    @Override
    @Transactional
    public HandoverResult handover(HandoverCommand command) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        Long sessionUserId = currentUserPort.getCurrentUserId();
        Instant now = Instant.now();

        Shift outgoing = shiftRepository.findOpenByCompany(companyId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "TUR_NO_OPEN_SHIFT",
                        "No hay un turno ABIERTO para relevar"
                ));

        configValidationPort.validateDetailBelongsToHeader(command.tipoTurnoConfigId(), HEADER_TIPO_TURNO, companyId);
        Employee incomingOperator = resolveAndValidateEmployeePin(companyId, command.empleadoEntranteId(), command.pinRapido());

        BigDecimal declaredOutgoingCash = resolveDeclaredCash(command.saldoFinalReal(), command.detalleBilletes());
        boolean migrateCash = command.migrarCaja() == null || command.migrarCaja();
        BigDecimal incomingInitialCash;
        if (migrateCash) {
            incomingInitialCash = declaredOutgoingCash;
        } else {
            incomingInitialCash = command.saldoInicialEntrante() != null
                    ? command.saldoInicialEntrante().setScale(4, RoundingMode.HALF_UP)
                    : declaredOutgoingCash;
            if (incomingInitialCash.compareTo(BigDecimal.ZERO) < 0) {
                throw new ShiftValidationException("TUR_NEGATIVE_INITIAL_FUND", "El saldo inicial del entrante no puede ser negativo");
            }
        }

        // Alertas no bloqueantes RN-TUR-05
        long pendingQuick = consolidationPort.countPendingQuickSales(companyId);
        long pendingSync = consolidationPort.countPendingSafeBoxSyncs(companyId);
        List<String> warnings = new ArrayList<>(pendingShiftWarningsPort.findPendingWarnings(companyId, outgoing.id()));
        if (pendingSync > 0) {
            warnings.add("Hay " + pendingSync + " retiro(s) a caja fuerte en estado PENDIENTE_SYNC.");
        }

        // Cierre del turno y caja saliente
        var closedSession = shiftTreasuryPort.closeCashSession(outgoing.id(), declaredOutgoingCash, command.detalleBilletes());
        if (closedSession.diferencia() != null && closedSession.diferencia().compareTo(BigDecimal.ZERO) != 0) {
            warnings.add("Arqueo saliente con diferencia de $"
                    + closedSession.diferencia().setScale(2, RoundingMode.HALF_UP)
                    + " (caja marcada como DESCUADRADA)");
        }

        String outgoingObs = mergeObservations(outgoing.observaciones(), command.observacionesCierre());
        // saveAndFlush fuerza el UPDATE a CERRADO antes del INSERT del turno entrante ABIERTO (uq_turno_abierto_por_company)
        Shift closedOutgoing = shiftRepository.saveAndFlush(new Shift(
                outgoing.id(),
                outgoing.companyId(),
                outgoing.userId(),
                outgoing.empleadoId(),
                outgoing.tipoTurnoConfigId(),
                outgoing.jornadaId(),
                outgoing.turnoAnteriorId(),
                outgoing.saldoHeredado(),
                outgoing.fechaApertura(),
                now,
                Shift.ShiftStatus.CERRADO,
                outgoingObs
        ));

        // Trazabilidad cuando se ajusta el saldo heredado al relevar
        String incomingObs = null;
        if (!migrateCash && incomingInitialCash.compareTo(declaredOutgoingCash) != 0) {
            incomingObs = "Relevo con ajuste de caja: saliente declaró $"
                    + declaredOutgoingCash.setScale(2, RoundingMode.HALF_UP)
                    + ", entrante inició con $"
                    + incomingInitialCash.setScale(2, RoundingMode.HALF_UP);
        }

        // Apertura del turno entrante dentro de la MISMA jornada_id (incluso tras cruzar 00:00)
        Shift incomingShift = shiftRepository.save(new Shift(
                null,
                companyId,
                sessionUserId,
                incomingOperator.id(),
                command.tipoTurnoConfigId(),
                outgoing.jornadaId(),
                outgoing.id(),
                declaredOutgoingCash,
                now,
                null,
                Shift.ShiftStatus.ABIERTO,
                incomingObs
        ));

        var incomingSession = shiftTreasuryPort.openCashSession(
                companyId,
                incomingShift.id(),
                sessionUserId,
                incomingInitialCash
        );

        String tipoNombre = configLookupPort.findDetailNameById(incomingShift.tipoTurnoConfigId()).orElse("Turno");
        var incomingView = new ManageShiftUseCase.ActiveShiftView(
                incomingShift,
                incomingOperator.nombre(),
                tipoNombre,
                incomingShift.formatElapsedHours(now),
                incomingSession
        );

        return new HandoverResult(closedOutgoing, closedSession, incomingView, warnings, pendingQuick, pendingSync);
    }

    @Override
    @Transactional
    public JornadaSummaryView endDay(EndDayCommand command) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        Long sessionUserId = currentUserPort.getCurrentUserId();
        Instant now = Instant.now();

        BusinessDay openDay = businessDayRepository.findOpenByCompanyId(companyId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "JOR_NO_OPEN_DAY",
                        "No hay una jornada comercial ABIERTA para cerrar"
                ));

        List<String> extraWarnings = new ArrayList<>();
        BigDecimal finalConsolidatedBalance = null;
        Long closedByEmployeeId = null;

        Optional<Shift> openShiftOpt = shiftRepository.findOpenByCompany(companyId);
        if (openShiftOpt.isPresent()) {
            Shift openShift = openShiftOpt.get();
            closedByEmployeeId = openShift.empleadoId();
            BigDecimal declaredCash = resolveDeclaredCash(command.saldoFinalReal(), command.detalleBilletes());
            var closedSession = shiftTreasuryPort.closeCashSession(openShift.id(), declaredCash, command.detalleBilletes());
            finalConsolidatedBalance = closedSession.saldoFinalReal();

            if (closedSession.diferencia() != null && closedSession.diferencia().compareTo(BigDecimal.ZERO) != 0) {
                extraWarnings.add("Último turno cerrado con diferencia de $"
                        + closedSession.diferencia().setScale(2, RoundingMode.HALF_UP));
            }

            shiftRepository.save(new Shift(
                    openShift.id(),
                    openShift.companyId(),
                    openShift.userId(),
                    openShift.empleadoId(),
                    openShift.tipoTurnoConfigId(),
                    openShift.jornadaId(),
                    openShift.turnoAnteriorId(),
                    openShift.saldoHeredado(),
                    openShift.fechaApertura(),
                    now,
                    Shift.ShiftStatus.CERRADO,
                    mergeObservations(openShift.observaciones(), command.observaciones())
            ));
        }

        List<Shift> shiftsInDay = shiftRepository.findAllByJornadaIdOrderByFechaAperturaAsc(openDay.id());
        if (!shiftsInDay.isEmpty()) {
            Shift lastShift = shiftsInDay.get(shiftsInDay.size() - 1);
            if (closedByEmployeeId == null) {
                closedByEmployeeId = lastShift.empleadoId();
            }
            if (finalConsolidatedBalance == null) {
                finalConsolidatedBalance = shiftTreasuryPort.findByTurnoId(lastShift.id())
                        .map(ShiftTreasuryPort.CashSessionSnapshot::saldoFinalReal)
                        .orElse(BigDecimal.ZERO);
            }
        }
        if (finalConsolidatedBalance == null) {
            finalConsolidatedBalance = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        }

        BusinessDay closedDay = businessDayRepository.save(new BusinessDay(
                openDay.id(),
                openDay.companyId(),
                openDay.abiertaPorUserId(),
                sessionUserId,
                openDay.abiertaPorEmpleadoId(),
                closedByEmployeeId,
                openDay.fechaApertura(),
                now,
                openDay.fondoInicial(),
                finalConsolidatedBalance,
                BusinessDay.BusinessDayStatus.CERRADA,
                mergeObservations(openDay.observaciones(), command.observaciones())
        ));

        return buildSummary(closedDay, shiftsInDay, extraWarnings, now);
    }

    @Override
    public List<JornadaSummaryView> listBusinessDays(BusinessDaySearchFilter filter) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        BusinessDaySearchFilter f = filter != null ? filter : BusinessDaySearchFilter.empty();
        Instant now = Instant.now();

        String normalizedEstado = (f.estado() == null || f.estado().isBlank() || "TODAS".equalsIgnoreCase(f.estado().trim())
                || "TODOS".equalsIgnoreCase(f.estado().trim()))
                ? null
                : f.estado().trim().toUpperCase();
        boolean applyDates = f.jornadaId() == null && f.turnoId() == null;

        List<JornadaSummaryView> results = new ArrayList<>();
        for (BusinessDay day : businessDayRepository.findAllByCompanyIdOrderByFechaAperturaDesc(companyId)) {
            if (f.jornadaId() != null && !f.jornadaId().equals(day.id())) {
                continue;
            }
            if (normalizedEstado != null && !normalizedEstado.equalsIgnoreCase(day.estado().name())) {
                continue;
            }
            if (applyDates) {
                if (f.desde() != null && day.fechaApertura().isBefore(f.desde())) {
                    continue;
                }
                if (f.hasta() != null && day.fechaApertura().isAfter(f.hasta())) {
                    continue;
                }
            }

            List<Shift> shifts = shiftRepository.findAllByJornadaIdOrderByFechaAperturaAsc(day.id());

            if (f.turnoId() != null && shifts.stream().noneMatch(s -> f.turnoId().equals(s.id()))) {
                continue;
            }
            if (f.empleadoId() != null) {
                boolean matchesEmployee = f.empleadoId().equals(day.abiertaPorEmpleadoId())
                        || f.empleadoId().equals(day.cerradaPorEmpleadoId())
                        || shifts.stream().anyMatch(s -> f.empleadoId().equals(s.empleadoId()));
                if (!matchesEmployee) {
                    continue;
                }
            }

            JornadaSummaryView summary = buildSummary(day, shifts, List.of(), now);

            if (Boolean.TRUE.equals(f.soloConDiferencia())) {
                boolean hasDiff = summary.diferenciaAcumulada().compareTo(BigDecimal.ZERO) != 0
                        || summary.turnos().stream().anyMatch(t ->
                        t.cashSession() != null
                                && t.cashSession().diferencia() != null
                                && t.cashSession().diferencia().compareTo(BigDecimal.ZERO) != 0
                );
                if (!hasDiff) {
                    continue;
                }
            }

            results.add(summary);
        }
        return results;
    }

    @Override
    public JornadaSummaryView getSummary(Long jornadaId) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        BusinessDay day = businessDayRepository.findByIdAndCompanyId(jornadaId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "JOR_NOT_FOUND",
                        "Jornada comercial no encontrada"
                ));
        List<Shift> shifts = shiftRepository.findAllByJornadaIdOrderByFechaAperturaAsc(day.id());
        return buildSummary(day, shifts, List.of(), Instant.now());
    }

    private JornadaSummaryView buildSummary(
            BusinessDay day,
            List<Shift> shifts,
            List<String> extraWarnings,
            Instant reference
    ) {
        Set<Long> employeeIds = new HashSet<>();
        if (day.abiertaPorEmpleadoId() != null) employeeIds.add(day.abiertaPorEmpleadoId());
        if (day.cerradaPorEmpleadoId() != null) employeeIds.add(day.cerradaPorEmpleadoId());
        shifts.stream().map(Shift::empleadoId).filter(Objects::nonNull).forEach(employeeIds::add);
        Map<Long, String> employeeNames = employeeRepository.findNamesByIds(employeeIds);

        Set<Long> userIds = new HashSet<>();
        userIds.add(day.abiertaPorUserId());
        if (day.cerradaPorUserId() != null) userIds.add(day.cerradaPorUserId());
        shifts.forEach(s -> userIds.add(s.userId()));
        Map<Long, String> userNames = userRepositoryPort.findNamesByIds(userIds);

        BigDecimal diferenciaAcumulada = BigDecimal.ZERO;
        List<ManageShiftUseCase.ShiftHistoryItemView> shiftViews = new ArrayList<>();
        List<Long> turnoIds = new ArrayList<>();

        for (Shift shift : shifts) {
            turnoIds.add(shift.id());
            var cs = shiftTreasuryPort.findByTurnoId(shift.id()).orElse(null);
            if (cs != null && cs.diferencia() != null) {
                diferenciaAcumulada = diferenciaAcumulada.add(cs.diferencia());
            }
            String operatorName = resolveOperatorName(shift.empleadoId(), shift.userId(), employeeNames, userNames);
            shiftViews.add(new ManageShiftUseCase.ShiftHistoryItemView(
                    shift,
                    operatorName,
                    configLookupPort.findDetailNameById(shift.tipoTurnoConfigId()).orElse("Turno"),
                    shift.formatElapsedHours(reference),
                    cs
            ));
        }

        var metrics = consolidationPort.calculateMetrics(day.companyId(), turnoIds);

        List<String> warnings = new ArrayList<>(extraWarnings);
        if (metrics.pendientesArticulosRapidos() > 0) {
            warnings.add("Hay " + metrics.pendientesArticulosRapidos() + " artículo(s) rápido(s) F10 en estado EN_ESPERA pendientes de conciliar.");
        }
        if (metrics.pendientesRetirosSync() > 0) {
            warnings.add("Hay " + metrics.pendientesRetirosSync() + " retiro(s) a caja fuerte en estado PENDIENTE_SYNC.");
        }

        String openedByName = resolveOperatorName(day.abiertaPorEmpleadoId(), day.abiertaPorUserId(), employeeNames, userNames);
        String closedByName = day.cerradaPorEmpleadoId() != null || day.cerradaPorUserId() != null
                ? resolveOperatorName(day.cerradaPorEmpleadoId(), day.cerradaPorUserId(), employeeNames, userNames)
                : null;

        return new JornadaSummaryView(
                day,
                openedByName,
                closedByName,
                shiftViews,
                metrics.ventasPorMedioPago(),
                metrics.totalIngresosCaja(),
                metrics.totalEgresosCaja(),
                metrics.totalRetirosCajaFuerte(),
                diferenciaAcumulada.setScale(4, RoundingMode.HALF_UP),
                warnings
        );
    }

    private ManageShiftUseCase.ActiveShiftView buildActiveShiftView(Shift shift, Instant now) {
        var cs = shiftTreasuryPort.findByTurnoId(shift.id()).orElse(null);
        String tipoNombre = configLookupPort.findDetailNameById(shift.tipoTurnoConfigId()).orElse("Turno");
        String operatorName;
        if (shift.empleadoId() != null) {
            operatorName = employeeRepository.findNamesByIds(Set.of(shift.empleadoId()))
                    .getOrDefault(shift.empleadoId(), "Empleado #" + shift.empleadoId());
        } else {
            operatorName = userRepositoryPort.findNamesByIds(Set.of(shift.userId()))
                    .getOrDefault(shift.userId(), "Usuario #" + shift.userId());
        }
        return new ManageShiftUseCase.ActiveShiftView(
                shift,
                operatorName,
                tipoNombre,
                shift.formatElapsedHours(now),
                cs
        );
    }

    private Employee resolveAndValidateEmployeePin(Long companyId, Long empleadoId, String pinRapido) {
        Employee employee = employeeRepository.findByIdAndCompanyId(empleadoId, companyId)
                .filter(Employee::visible)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "TUR_EMPLOYEE_NOT_FOUND",
                        "Empleado no encontrado o inactivo en esta sucursal"
                ));

        if (employee.hasQuickPin()) {
            if (pinRapido == null || pinRapido.isBlank()
                    || !passwordEncoder.matches(pinRapido, employee.pinRapidoHash())) {
                throw new ShiftValidationException(
                        "INVALID_PIN",
                        "PIN rápido incorrecto para el empleado seleccionado"
                );
            }
        }
        return employee;
    }

    private static String resolveOperatorName(
            Long empleadoId,
            Long userId,
            Map<Long, String> employeeNames,
            Map<Long, String> userNames
    ) {
        if (empleadoId != null && employeeNames.containsKey(empleadoId)) {
            return employeeNames.get(empleadoId);
        }
        if (userId != null) {
            return userNames.getOrDefault(userId, "Usuario #" + userId);
        }
        return "Operador";
    }

    private BigDecimal findLatestClosedBalance(Long companyId) {
        return businessDayRepository.findLatestClosedByCompanyId(companyId)
                .map(BusinessDay::saldoFinalConsolidado)
                .filter(Objects::nonNull)
                .orElse(BigDecimal.ZERO);
    }

    private BigDecimal resolveDeclaredCash(BigDecimal saldoFinalReal, Map<String, Integer> detalleBilletes) {
        if (saldoFinalReal != null) {
            if (saldoFinalReal.compareTo(BigDecimal.ZERO) < 0) {
                throw new ShiftValidationException("TUR_NEGATIVE_REAL_BALANCE", "El saldo real no puede ser negativo");
            }
            return saldoFinalReal.setScale(4, RoundingMode.HALF_UP);
        }

        if (detalleBilletes != null && !detalleBilletes.isEmpty()) {
            BigDecimal sum = BigDecimal.ZERO;
            for (var entry : detalleBilletes.entrySet()) {
                try {
                    BigDecimal denom = new BigDecimal(entry.getKey().trim());
                    int count = entry.getValue() != null ? entry.getValue() : 0;
                    if (denom.compareTo(BigDecimal.ZERO) <= 0 || count < 0) {
                        throw new ShiftValidationException(
                                "TUR_INVALID_BILLS",
                                "Denominación o cantidad inválida en el desglose de billetes"
                        );
                    }
                    sum = sum.add(denom.multiply(BigDecimal.valueOf(count)));
                } catch (NumberFormatException ex) {
                    throw new ShiftValidationException(
                            "TUR_INVALID_BILLS",
                            "Denominación no numérica en detalle_billetes: " + entry.getKey()
                    );
                }
            }
            return sum.setScale(4, RoundingMode.HALF_UP);
        }

        throw new ShiftValidationException(
                "TUR_DECLARATION_REQUIRED",
                "Debe ingresar saldo_final_real o el desglose en detalle_billetes"
        );
    }

    private static String mergeObservations(String existing, String closingObs) {
        if (closingObs == null || closingObs.isBlank()) {
            return existing;
        }
        if (existing == null || existing.isBlank()) {
            return closingObs.trim();
        }
        return existing + " | Cierre: " + closingObs.trim();
    }

    private static String trimToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
