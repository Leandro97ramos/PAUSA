package com.pausa.api.treasury.application.service;

import com.pausa.api.config.domain.port.out.ConfigLookupPort;
import com.pausa.api.config.domain.port.out.ConfigValidationPort;
import com.pausa.api.shared.domain.exception.ResourceNotFoundException;
import com.pausa.api.shared.domain.port.out.CurrentUserPort;
import com.pausa.api.shifts.domain.port.out.ActiveShiftPort;
import com.pausa.api.shifts.domain.port.out.ShiftTreasuryPort;
import com.pausa.api.treasury.domain.exception.InsufficientTheoreticalCashWarningException;
import com.pausa.api.treasury.domain.model.CashMovement;
import com.pausa.api.treasury.domain.model.CashSession;
import com.pausa.api.treasury.domain.model.TheoreticalCashCalculator;
import com.pausa.api.treasury.domain.port.in.TreasuryUseCase;
import com.pausa.api.treasury.domain.port.out.CashMovementRepositoryPort;
import com.pausa.api.treasury.domain.port.out.CashSessionRepositoryPort;
import com.pausa.api.treasury.domain.port.out.ExternalCashFlowsPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class TreasuryService implements TreasuryUseCase, ShiftTreasuryPort {

    private static final String HEADER_MOTIVO_INGRESO = "MOTIVO_INGRESO";
    private static final String HEADER_MOTIVO_EGRESO = "MOTIVO_EGRESO";

    private final CashSessionRepositoryPort cashSessionRepository;
    private final CashMovementRepositoryPort cashMovementRepository;
    private final ExternalCashFlowsPort externalCashFlowsPort;
    private final ActiveShiftPort activeShiftPort;
    private final ConfigValidationPort configValidationPort;
    private final ConfigLookupPort configLookupPort;
    private final CurrentUserPort currentUserPort;

    public TreasuryService(
            CashSessionRepositoryPort cashSessionRepository,
            CashMovementRepositoryPort cashMovementRepository,
            ExternalCashFlowsPort externalCashFlowsPort,
            ActiveShiftPort activeShiftPort,
            ConfigValidationPort configValidationPort,
            ConfigLookupPort configLookupPort,
            CurrentUserPort currentUserPort
    ) {
        this.cashSessionRepository = cashSessionRepository;
        this.cashMovementRepository = cashMovementRepository;
        this.externalCashFlowsPort = externalCashFlowsPort;
        this.activeShiftPort = activeShiftPort;
        this.configValidationPort = configValidationPort;
        this.configLookupPort = configLookupPort;
        this.currentUserPort = currentUserPort;
    }

    @Override
    @Transactional
    public CashSessionSnapshot openCashSession(
            Long companyId,
            Long turnoId,
            Long userId,
            BigDecimal saldoInicial
    ) {
        CashSession created = cashSessionRepository.save(new CashSession(
                null,
                companyId,
                turnoId,
                userId,
                Instant.now(),
                saldoInicial != null ? saldoInicial : BigDecimal.ZERO,
                null,
                null,
                null,
                null,
                null,
                CashSession.CashSessionStatus.ABIERTA
        ));
        return toSnapshot(created);
    }

    @Override
    @Transactional
    public CashSessionSnapshot closeCashSession(
            Long turnoId,
            BigDecimal saldoFinalReal,
            Map<String, Integer> detalleBilletes
    ) {
        CashSession session = cashSessionRepository.findByTurnoId(turnoId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "CAJ_SESSION_NOT_FOUND",
                        "Sesión de caja no encontrada para el turno " + turnoId
                ));

        var components = buildCashComponents(session);
        BigDecimal teorico = components.efectivoTeorico();
        BigDecimal real = saldoFinalReal.setScale(4, RoundingMode.HALF_UP);
        BigDecimal diferencia = real.subtract(teorico).setScale(4, RoundingMode.HALF_UP);

        // RN-CAJ-04: diferencia == 0 -> CERRADA, diferencia != 0 -> DESCUADRADA
        CashSession.CashSessionStatus targetStatus = diferencia.compareTo(BigDecimal.ZERO) == 0
                ? CashSession.CashSessionStatus.CERRADA
                : CashSession.CashSessionStatus.DESCUADRADA;

        CashSession closed = cashSessionRepository.save(new CashSession(
                session.id(),
                session.companyId(),
                session.turnoId(),
                session.userId(),
                session.fechaApertura(),
                session.saldoInicial(),
                Instant.now(),
                teorico,
                real,
                diferencia,
                detalleBilletes,
                targetStatus
        ));
        return toSnapshot(closed);
    }

    @Override
    public Optional<CashSessionSnapshot> findByTurnoId(Long turnoId) {
        return cashSessionRepository.findByTurnoId(turnoId).map(this::toSnapshot);
    }

    @Override
    public CashDashboardView getCurrentCashDashboard() {
        Long companyId = currentUserPort.getCurrentCompanyId();
        Long userId = currentUserPort.getCurrentUserId();

        // RN-TUR-01: Requiere turno ABIERTO
        var activeShift = activeShiftPort.requireOpenShift(companyId, userId);
        CashSession session = cashSessionRepository.findByTurnoId(activeShift.turnoId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "CAJ_SESSION_NOT_FOUND",
                        "Sesión de caja no encontrada para el turno activo"
                ));

        var components = buildCashComponents(session);
        BigDecimal abonosTransferencia = nz(externalCashFlowsPort.sumAbonosFiadosTransferenciaByCajaSesion(session.id()));
        BigDecimal ventasTransferencia = nz(externalCashFlowsPort.sumVentasTransferenciaByTurno(session.turnoId()))
                .add(abonosTransferencia);
        BigDecimal ganadoTurno = nz(externalCashFlowsPort.sumGananciaEstimadaByTurno(session.turnoId()));

        List<MovementItemView> movimientos = cashMovementRepository
                .findByCajaSesionIdOrderByFechaDesc(session.id())
                .stream()
                .map(m -> new MovementItemView(
                        m,
                        configLookupPort.findDetailNameById(m.tipoMovimientoConfigId()).orElse(null)
                ))
                .toList();

        return new CashDashboardView(
                session,
                session.saldoInicial(),
                nz(components.ventasEfectivo()),
                ventasTransferencia,
                nz(components.abonosFiadosEfectivo()),
                abonosTransferencia,
                nz(components.retirosCajaFuerte()),
                ganadoTurno,
                nz(components.ingresosManuales()),
                nz(components.egresosManuales()),
                components.totalIngresos(),
                components.totalEgresos(),
                components.efectivoTeorico(),
                movimientos
        );
    }

    private static BigDecimal nz(BigDecimal val) {
        return val != null ? val : BigDecimal.ZERO;
    }

    @Override
    @Transactional
    public MovementItemView registerMovement(RegisterMovementCommand command) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        Long userId = currentUserPort.getCurrentUserId();

        // RN-TUR-01: Rechazar con 403 si no hay turno ABIERTO
        var activeShift = activeShiftPort.requireOpenShift(companyId, userId);
        CashSession session = cashSessionRepository.findByTurnoId(activeShift.turnoId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "CAJ_SESSION_NOT_FOUND",
                        "Sesión de caja no encontrada para el turno activo"
                ));

        boolean esIngreso = Boolean.TRUE.equals(command.esIngreso());
        BigDecimal monto = command.monto().setScale(4, RoundingMode.HALF_UP);

        // RN-CAJ-03 & RN-CFG-03: tipo_movimiento_config_id es opcional, pero si viene se valida cabecera
        if (command.tipoMovimientoConfigId() != null) {
            String expectedHeader = esIngreso ? HEADER_MOTIVO_INGRESO : HEADER_MOTIVO_EGRESO;
            configValidationPort.validateDetailBelongsToHeader(
                    command.tipoMovimientoConfigId(), expectedHeader, companyId
            );
        }

        // RN-CAJ-02: Si es egreso mayor al efectivo teórico y no fue confirmado explícitamente, advertir con 409
        if (!esIngreso) {
            BigDecimal efectivoTeorico = buildCashComponents(session).efectivoTeorico();
            if (monto.compareTo(efectivoTeorico) > 0 && !command.confirmarSinSaldo()) {
                throw new InsufficientTheoreticalCashWarningException(monto, efectivoTeorico);
            }
        }

        CashMovement saved = cashMovementRepository.save(new CashMovement(
                null,
                session.id(),
                userId,
                command.tipoMovimientoConfigId(),
                command.destino().trim(),
                esIngreso,
                monto,
                command.descripcion().trim(),
                command.referenciaExterna(),
                command.comprobanteUrl(),
                Instant.now()
        ));

        String tipoNombre = configLookupPort.findDetailNameById(saved.tipoMovimientoConfigId()).orElse(null);
        return new MovementItemView(saved, tipoNombre);
    }

    @Override
    public PagedMovementsView listMovements(MovementSearchFilter filter, int page, int size) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        return cashMovementRepository.searchMovements(companyId, filter, safePage, safeSize);
    }

    private TheoreticalCashCalculator.CashComponents buildCashComponents(CashSession session) {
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
        );
    }

    private CashSessionSnapshot toSnapshot(CashSession s) {
        return new CashSessionSnapshot(
                s.id(),
                s.turnoId(),
                s.saldoInicial(),
                s.saldoFinalTeorico(),
                s.saldoFinalReal(),
                s.diferencia(),
                s.estado().name()
        );
    }
}
