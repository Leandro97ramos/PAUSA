package com.pausa.api.treasury.infrastructure.adapter.out.persistence;

import com.pausa.api.shared.domain.exception.ResourceNotFoundException;
import com.pausa.api.treasury.domain.model.CashMovement;
import com.pausa.api.treasury.domain.model.CashSession;
import com.pausa.api.treasury.domain.port.out.ActiveCashSessionPort;
import com.pausa.api.treasury.domain.port.out.CashMovementRepositoryPort;
import com.pausa.api.treasury.domain.port.out.CashSessionRepositoryPort;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Component
public class TreasuryPersistenceAdapter implements
        CashSessionRepositoryPort,
        CashMovementRepositoryPort,
        ActiveCashSessionPort {

    private final CashSessionJpaRepository cashSessionRepository;
    private final CashMovementJpaRepository cashMovementRepository;

    public TreasuryPersistenceAdapter(
            CashSessionJpaRepository cashSessionRepository,
            CashMovementJpaRepository cashMovementRepository
    ) {
        this.cashSessionRepository = cashSessionRepository;
        this.cashMovementRepository = cashMovementRepository;
    }

    @Override
    public Optional<CashSession> findByTurnoId(Long turnoId) {
        return cashSessionRepository.findByTurnoId(turnoId).map(this::toSessionDomain);
    }

    @Override
    public Optional<CashSession> findById(Long id) {
        return cashSessionRepository.findById(id).map(this::toSessionDomain);
    }

    @Override
    public CashSession save(CashSession session) {
        CashSessionEntity entity = session.id() != null
                ? cashSessionRepository.findById(session.id()).orElseGet(CashSessionEntity::new)
                : new CashSessionEntity();

        entity.setCompanyId(session.companyId());
        entity.setTurnoId(session.turnoId());
        entity.setUserId(session.userId());
        entity.setFechaApertura(session.fechaApertura());
        entity.setSaldoInicial(session.saldoInicial());
        entity.setFechaCierre(session.fechaCierre());
        entity.setSaldoFinalTeorico(session.saldoFinalTeorico());
        entity.setSaldoFinalReal(session.saldoFinalReal());
        entity.setDiferencia(session.diferencia());
        entity.setDetalleBilletes(session.detalleBilletes());
        entity.setEstado(session.estado().name());

        return toSessionDomain(cashSessionRepository.save(entity));
    }

    @Override
    public CashMovement save(CashMovement movement) {
        CashMovementEntity entity = new CashMovementEntity();
        entity.setCajaSesionId(movement.cajaSesionId());
        entity.setUserId(movement.userId());
        entity.setTipoMovimientoConfigId(movement.tipoMovimientoConfigId());
        entity.setDestino(movement.destino());
        entity.setEsIngreso(movement.esIngreso());
        entity.setMonto(movement.monto());
        entity.setDescripcion(movement.descripcion());
        entity.setReferenciaExterna(movement.referenciaExterna());
        entity.setComprobanteUrl(movement.comprobanteUrl());
        entity.setFechaMovimiento(movement.fechaMovimiento());

        return toMovementDomain(cashMovementRepository.save(entity));
    }

    @Override
    public List<CashMovement> findByCajaSesionIdOrderByFechaDesc(Long cajaSesionId) {
        return cashMovementRepository.findAllByCajaSesionIdOrderByFechaMovimientoDesc(cajaSesionId)
                .stream()
                .map(this::toMovementDomain)
                .toList();
    }

    @Override
    public BigDecimal sumByCajaSesionIdAndEsIngreso(Long cajaSesionId, boolean esIngreso) {
        BigDecimal sum = cashMovementRepository.sumByCajaSesionIdAndEsIngreso(cajaSesionId, esIngreso);
        return sum != null ? sum : BigDecimal.ZERO;
    }

    @Override
    public Long requireOpenCashSessionIdByTurno(Long turnoId) {
        return cashSessionRepository.findByTurnoId(turnoId)
                .map(CashSessionEntity::getId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "CAJ_SESSION_NOT_FOUND",
                        "Sesión de caja no encontrada para el turno activo " + turnoId
                ));
    }

    private CashSession toSessionDomain(CashSessionEntity e) {
        return new CashSession(
                e.getId(),
                e.getCompanyId(),
                e.getTurnoId(),
                e.getUserId(),
                e.getFechaApertura(),
                e.getSaldoInicial(),
                e.getFechaCierre(),
                e.getSaldoFinalTeorico(),
                e.getSaldoFinalReal(),
                e.getDiferencia(),
                e.getDetalleBilletes(),
                CashSession.CashSessionStatus.valueOf(e.getEstado())
        );
    }

    private CashMovement toMovementDomain(CashMovementEntity e) {
        return new CashMovement(
                e.getId(),
                e.getCajaSesionId(),
                e.getUserId(),
                e.getTipoMovimientoConfigId(),
                e.getDestino(),
                e.isEsIngreso(),
                e.getMonto(),
                e.getDescripcion(),
                e.getReferenciaExterna(),
                e.getComprobanteUrl(),
                e.getFechaMovimiento()
        );
    }
}
