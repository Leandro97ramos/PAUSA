package com.pausa.api.treasury.infrastructure.adapter.out.persistence;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface SafeBoxWithdrawalJpaRepository extends JpaRepository<SafeBoxWithdrawalEntity, Long> {

    @Query("""
            SELECT r FROM SafeBoxWithdrawalEntity r, CashSessionEntity cs
            WHERE cs.id = r.cajaSesionId
              AND r.id = :id
              AND cs.companyId = :companyId
            """)
    Optional<SafeBoxWithdrawalEntity> findByIdAndCompanyId(
            @Param("id") Long id,
            @Param("companyId") Long companyId
    );

    @Query("""
            SELECT r FROM SafeBoxWithdrawalEntity r, CashSessionEntity cs
            WHERE cs.id = r.cajaSesionId
              AND cs.companyId = :companyId
              AND (:filterStatus = FALSE OR UPPER(r.syncStatus) = :syncStatus)
              AND (:filterSesion = FALSE OR r.cajaSesionId = :cajaSesionId)
            ORDER BY r.fechaRetiro DESC, r.id DESC
            """)
    List<SafeBoxWithdrawalEntity> findByCompany(
            @Param("companyId") Long companyId,
            @Param("filterStatus") boolean filterStatus,
            @Param("syncStatus") String syncStatus,
            @Param("filterSesion") boolean filterSesion,
            @Param("cajaSesionId") Long cajaSesionId
    );

    @Query("""
            SELECT r FROM SafeBoxWithdrawalEntity r
            WHERE r.syncStatus = 'PENDIENTE_SYNC'
            ORDER BY r.fechaRetiro ASC, r.id ASC
            """)
    List<SafeBoxWithdrawalEntity> findPendingForSync(Pageable pageable);

    @Query("""
            SELECT COALESCE(SUM(r.monto), 0)
            FROM SafeBoxWithdrawalEntity r, CashSessionEntity cs
            WHERE cs.id = r.cajaSesionId
              AND cs.companyId = :companyId
            """)
    BigDecimal sumMontoByCompanyId(@Param("companyId") Long companyId);

    @Query("""
            SELECT COALESCE(SUM(r.monto), 0)
            FROM SafeBoxWithdrawalEntity r
            WHERE r.cajaSesionId = :cajaSesionId
            """)
    BigDecimal sumMontoByCajaSesionId(@Param("cajaSesionId") Long cajaSesionId);
}
