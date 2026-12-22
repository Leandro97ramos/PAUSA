package com.pausa.api.treasury.infrastructure.adapter.out.persistence;

import com.pausa.api.treasury.domain.model.SafeBoxWithdrawal;
import com.pausa.api.treasury.domain.port.out.SafeBoxWithdrawalRepositoryPort;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Component
public class SafeBoxPersistenceAdapter implements SafeBoxWithdrawalRepositoryPort {

    private final SafeBoxWithdrawalJpaRepository withdrawalRepository;
    private final CashSessionJpaRepository cashSessionRepository;

    public SafeBoxPersistenceAdapter(
            SafeBoxWithdrawalJpaRepository withdrawalRepository,
            CashSessionJpaRepository cashSessionRepository
    ) {
        this.withdrawalRepository = withdrawalRepository;
        this.cashSessionRepository = cashSessionRepository;
    }

    @Override
    public SafeBoxWithdrawal save(SafeBoxWithdrawal w) {
        SafeBoxWithdrawalEntity entity = w.id() != null
                ? withdrawalRepository.findById(w.id()).orElseGet(SafeBoxWithdrawalEntity::new)
                : new SafeBoxWithdrawalEntity();
        entity.setCajaSesionId(w.cajaSesionId());
        entity.setUserId(w.userId());
        entity.setMonto(w.monto());
        entity.setFechaRetiro(w.fechaRetiro() != null ? w.fechaRetiro() : Instant.now());
        entity.setObservaciones(w.observaciones());
        entity.setSyncStatus(w.syncStatus().name());
        entity.setSyncIntentos(w.syncIntentos());
        entity.setFechaSincronizacion(w.fechaSincronizacion());
        return toDomain(withdrawalRepository.save(entity));
    }

    @Override
    public Optional<SafeBoxWithdrawal> findByIdAndCompanyId(Long id, Long companyId) {
        return withdrawalRepository.findByIdAndCompanyId(id, companyId).map(this::toDomain);
    }

    @Override
    public Optional<Long> findCompanyIdByCajaSesionId(Long cajaSesionId) {
        return cashSessionRepository.findById(cajaSesionId).map(CashSessionEntity::getCompanyId);
    }

    @Override
    public List<SafeBoxWithdrawal> findByCompany(Long companyId, String syncStatus, Long cajaSesionId) {
        boolean filterStatus = syncStatus != null && !syncStatus.isBlank();
        String safeStatus = filterStatus ? syncStatus.trim().toUpperCase(Locale.ROOT) : "";
        boolean filterSesion = cajaSesionId != null;
        Long safeSesionId = filterSesion ? cajaSesionId : -1L;
        return withdrawalRepository.findByCompany(
                companyId,
                filterStatus,
                safeStatus,
                filterSesion,
                safeSesionId
        ).stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public List<SafeBoxWithdrawal> findPendingForBackgroundSync(int limit) {
        return withdrawalRepository.findPendingForSync(PageRequest.of(0, Math.max(1, limit))).stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public BigDecimal sumMontoByCompanyId(Long companyId) {
        BigDecimal sum = withdrawalRepository.sumMontoByCompanyId(companyId);
        return sum != null ? sum : BigDecimal.ZERO;
    }

    @Override
    public BigDecimal sumMontoByCajaSesionId(Long cajaSesionId) {
        BigDecimal sum = withdrawalRepository.sumMontoByCajaSesionId(cajaSesionId);
        return sum != null ? sum : BigDecimal.ZERO;
    }

    private SafeBoxWithdrawal toDomain(SafeBoxWithdrawalEntity e) {
        return new SafeBoxWithdrawal(
                e.getId(),
                e.getCajaSesionId(),
                e.getUserId(),
                e.getMonto(),
                e.getFechaRetiro(),
                e.getObservaciones(),
                SafeBoxWithdrawal.SyncStatus.valueOf(e.getSyncStatus()),
                e.getSyncIntentos(),
                e.getFechaSincronizacion()
        );
    }
}
