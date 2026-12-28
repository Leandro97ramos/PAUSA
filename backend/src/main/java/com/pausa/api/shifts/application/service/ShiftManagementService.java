package com.pausa.api.shifts.application.service;

import com.pausa.api.auth.domain.port.out.EmployeeRepositoryPort;
import com.pausa.api.auth.domain.port.out.UserRepositoryPort;
import com.pausa.api.config.domain.port.out.ConfigLookupPort;
import com.pausa.api.config.domain.port.out.ConfigValidationPort;
import com.pausa.api.shared.domain.exception.ConflictException;
import com.pausa.api.shared.domain.exception.ResourceNotFoundException;
import com.pausa.api.shared.domain.port.out.CurrentUserPort;
import com.pausa.api.shifts.domain.exception.ShiftValidationException;
import com.pausa.api.shifts.domain.model.Shift;
import com.pausa.api.shifts.domain.port.in.ManageShiftUseCase;
import com.pausa.api.shifts.domain.port.out.PendingShiftWarningsPort;
import com.pausa.api.shifts.domain.port.out.ShiftRepositoryPort;
import com.pausa.api.shifts.domain.port.out.ShiftTreasuryPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class ShiftManagementService implements ManageShiftUseCase {

    private static final String HEADER_TIPO_TURNO = "TIPO_TURNO";

    private final ShiftRepositoryPort shiftRepository;
    private final ShiftTreasuryPort shiftTreasuryPort;
    private final ConfigValidationPort configValidationPort;
    private final ConfigLookupPort configLookupPort;
    private final EmployeeRepositoryPort employeeRepository;
    private final UserRepositoryPort userRepositoryPort;
    private final PendingShiftWarningsPort pendingShiftWarningsPort;
    private final CurrentUserPort currentUserPort;

    public ShiftManagementService(
            ShiftRepositoryPort shiftRepository,
            ShiftTreasuryPort shiftTreasuryPort,
            ConfigValidationPort configValidationPort,
            ConfigLookupPort configLookupPort,
            EmployeeRepositoryPort employeeRepository,
            UserRepositoryPort userRepositoryPort,
            PendingShiftWarningsPort pendingShiftWarningsPort,
            CurrentUserPort currentUserPort
    ) {
        this.shiftRepository = shiftRepository;
        this.shiftTreasuryPort = shiftTreasuryPort;
        this.configValidationPort = configValidationPort;
        this.configLookupPort = configLookupPort;
        this.employeeRepository = employeeRepository;
        this.userRepositoryPort = userRepositoryPort;
        this.pendingShiftWarningsPort = pendingShiftWarningsPort;
        this.currentUserPort = currentUserPort;
    }

    @Override
    @Transactional
    public ActiveShiftView openShift(OpenShiftCommand command) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        Long userId = currentUserPort.getCurrentUserId();

        // RN-TUR-02: Un solo turno abierto por sucursal
        if (shiftRepository.findOpenByCompany(companyId).isPresent()) {
            throw new ConflictException(
                    "TUR_ALREADY_OPEN",
                    "Ya existe un turno ABIERTO en esta sucursal. Debés cerrarlo o hacer relevo rápido antes de abrir uno nuevo."
            );
        }

        // RN-CFG-03: Validar tipo de turno
        configValidationPort.validateDetailBelongsToHeader(
                command.tipoTurnoConfigId(), HEADER_TIPO_TURNO, companyId
        );

        BigDecimal fondoInicial = command.fondoCajaInicial() != null
                ? command.fondoCajaInicial().setScale(4, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        if (fondoInicial.compareTo(BigDecimal.ZERO) < 0) {
            throw new ShiftValidationException("TUR_NEGATIVE_INITIAL_FUND", "El fondo inicial no puede ser negativo");
        }

        Instant now = Instant.now();
        Shift createdShift = shiftRepository.save(new Shift(
                null,
                companyId,
                userId,
                command.tipoTurnoConfigId(),
                now,
                null,
                Shift.ShiftStatus.ABIERTO,
                command.observaciones()
        ));

        // RN-TUR-03: Creación atómica 1:1 de caja_sesiones
        var cashSession = shiftTreasuryPort.openCashSession(
                companyId,
                createdShift.id(),
                userId,
                fondoInicial
        );

        String tipoNombre = configLookupPort.findDetailNameById(createdShift.tipoTurnoConfigId()).orElse("Turno");
        return new ActiveShiftView(
                createdShift,
                currentUserPort.getCurrentNombre(),
                tipoNombre,
                createdShift.formatElapsedHours(now),
                cashSession
        );
    }

    @Override
    @Transactional
    public CloseShiftResult closeShift(CloseShiftCommand command) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        Long userId = currentUserPort.getCurrentUserId();

        Shift openShift = shiftRepository.findOpenByCompany(companyId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "TUR_NO_OPEN_SHIFT",
                        "No hay un turno ABIERTO para cerrar"
                ));

        BigDecimal declaredCash = resolveDeclaredCash(command.saldoFinalReal(), command.detalleBilletes());

        // RN-TUR-05: Consultar pendientes de forma informativa (NO bloqueante)
        List<String> warnings = new ArrayList<>(
                pendingShiftWarningsPort.findPendingWarnings(companyId, openShift.id())
        );

        // RN-TUR-03 & RN-CAJ-04: Cerrar sesión de caja asociada
        var closedSession = shiftTreasuryPort.closeCashSession(
                openShift.id(),
                declaredCash,
                command.detalleBilletes()
        );

        if (closedSession.diferencia() != null && closedSession.diferencia().compareTo(BigDecimal.ZERO) != 0) {
            warnings.add("Arqueo con diferencia de $"
                    + closedSession.diferencia().setScale(2, RoundingMode.HALF_UP)
                    + " (caja marcada como DESCUADRADA)");
        }

        String mergedObs = mergeObservations(openShift.observaciones(), command.observaciones());
        Shift closedShift = shiftRepository.save(new Shift(
                openShift.id(),
                openShift.companyId(),
                openShift.userId(),
                openShift.empleadoId(),
                openShift.tipoTurnoConfigId(),
                openShift.jornadaId(),
                openShift.turnoAnteriorId(),
                openShift.saldoHeredado(),
                openShift.fechaApertura(),
                Instant.now(),
                Shift.ShiftStatus.CERRADO,
                mergedObs
        ));

        return new CloseShiftResult(closedShift, closedSession, warnings);
    }

    @Override
    public Optional<ActiveShiftView> getCurrentShift() {
        Long companyId = currentUserPort.getCurrentCompanyId();
        Instant now = Instant.now();

        return shiftRepository.findOpenByCompany(companyId)
                .map(shift -> {
                    var cashSession = shiftTreasuryPort.findByTurnoId(shift.id()).orElse(null);
                    String tipoNombre = configLookupPort.findDetailNameById(shift.tipoTurnoConfigId()).orElse("Turno");
                    String operatorName = shift.empleadoId() != null
                            ? employeeRepository.findNamesByIds(Set.of(shift.empleadoId()))
                                    .getOrDefault(shift.empleadoId(), "Empleado #" + shift.empleadoId())
                            : userRepositoryPort.findNamesByIds(Set.of(shift.userId()))
                                    .getOrDefault(shift.userId(), currentUserPort.getCurrentNombre());
                    return new ActiveShiftView(
                            shift,
                            operatorName,
                            tipoNombre,
                            shift.formatElapsedHours(now),
                            cashSession
                    );
                });
    }

    @Override
    public PagedShiftHistory getHistory(ShiftSearchFilter filter, int page, int size) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        ShiftSearchFilter f = filter != null ? filter : ShiftSearchFilter.empty();

        List<Shift> pageShifts;
        long totalElements;
        int totalPages;
        Map<Long, ShiftTreasuryPort.CashSessionSnapshot> cashSessionCache = new java.util.HashMap<>();

        if (f.isEmpty()) {
            var paged = shiftRepository.findHistoryByCompany(companyId, safePage, safeSize);
            pageShifts = paged.items();
            totalElements = paged.totalElements();
            totalPages = paged.totalPages();
        } else {
            String normalizedEstado = (f.estado() == null || f.estado().isBlank() || "TODOS".equalsIgnoreCase(f.estado().trim())
                    || "TODAS".equalsIgnoreCase(f.estado().trim()))
                    ? null
                    : f.estado().trim().toUpperCase();
            boolean applyDates = f.jornadaId() == null && f.turnoId() == null;

            List<Shift> filtered = new ArrayList<>();
            for (Shift s : shiftRepository.findAllByCompanyIdOrderByFechaAperturaDesc(companyId)) {
                if (f.jornadaId() != null && !f.jornadaId().equals(s.jornadaId())) {
                    continue;
                }
                if (f.turnoId() != null && !f.turnoId().equals(s.id())) {
                    continue;
                }
                if (normalizedEstado != null && !normalizedEstado.equalsIgnoreCase(s.estado().name())) {
                    continue;
                }
                if (f.empleadoId() != null && !f.empleadoId().equals(s.empleadoId())) {
                    continue;
                }
                if (applyDates) {
                    if (f.desde() != null && s.fechaApertura().isBefore(f.desde())) {
                        continue;
                    }
                    if (f.hasta() != null && s.fechaApertura().isAfter(f.hasta())) {
                        continue;
                    }
                }
                if (Boolean.TRUE.equals(f.soloConDiferencia())) {
                    var cs = shiftTreasuryPort.findByTurnoId(s.id()).orElse(null);
                    cashSessionCache.put(s.id(), cs);
                    if (cs == null || cs.diferencia() == null || cs.diferencia().compareTo(BigDecimal.ZERO) == 0) {
                        continue;
                    }
                }
                filtered.add(s);
            }

            totalElements = filtered.size();
            totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / safeSize);
            int fromIndex = safePage * safeSize;
            int toIndex = Math.min(fromIndex + safeSize, filtered.size());
            pageShifts = fromIndex >= filtered.size() ? List.of() : filtered.subList(fromIndex, toIndex);
        }

        Set<Long> employeeIds = pageShifts.stream()
                .map(Shift::empleadoId)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> employeeNames = employeeRepository.findNamesByIds(employeeIds);
        Set<Long> userIds = pageShifts.stream().map(Shift::userId).collect(Collectors.toSet());
        Map<Long, String> userNames = userRepositoryPort.findNamesByIds(userIds);
        Instant now = Instant.now();

        List<ShiftHistoryItemView> views = pageShifts.stream()
                .map(shift -> new ShiftHistoryItemView(
                        shift,
                        shift.empleadoId() != null && employeeNames.containsKey(shift.empleadoId())
                                ? employeeNames.get(shift.empleadoId())
                                : userNames.getOrDefault(shift.userId(), "Usuario #" + shift.userId()),
                        configLookupPort.findDetailNameById(shift.tipoTurnoConfigId()).orElse("Turno"),
                        shift.formatElapsedHours(now),
                        cashSessionCache.containsKey(shift.id())
                                ? cashSessionCache.get(shift.id())
                                : shiftTreasuryPort.findByTurnoId(shift.id()).orElse(null)
                ))
                .toList();

        return new PagedShiftHistory(
                views,
                safePage,
                safeSize,
                totalElements,
                totalPages
        );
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

    private String mergeObservations(String existing, String closingObs) {
        if (closingObs == null || closingObs.isBlank()) {
            return existing;
        }
        if (existing == null || existing.isBlank()) {
            return closingObs.trim();
        }
        return existing + " | Cierre: " + closingObs.trim();
    }
}
