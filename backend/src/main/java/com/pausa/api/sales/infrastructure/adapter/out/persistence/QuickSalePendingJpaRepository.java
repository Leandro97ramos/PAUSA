package com.pausa.api.sales.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface QuickSalePendingJpaRepository extends JpaRepository<QuickSalePendingEntity, Long> {

    @Query("""
            SELECT q FROM QuickSalePendingEntity q
            JOIN FETCH q.detalleVenta dv
            JOIN FETCH dv.venta v
            WHERE q.id = :id AND v.companyId = :companyId
            """)
    Optional<QuickSalePendingEntity> findByIdAndCompanyId(
            @Param("id") Long id,
            @Param("companyId") Long companyId
    );

    @Query("""
            SELECT q FROM QuickSalePendingEntity q
            JOIN FETCH q.detalleVenta dv
            JOIN FETCH dv.venta v
            WHERE v.companyId = :companyId
              AND (:filterEstado = FALSE OR UPPER(q.estado) = :estado)
            ORDER BY v.fecha DESC, q.id DESC
            """)
    List<QuickSalePendingEntity> findByCompanyAndOptionalStatus(
            @Param("companyId") Long companyId,
            @Param("filterEstado") boolean filterEstado,
            @Param("estado") String estado
    );

    @Query("""
            SELECT COUNT(q) FROM QuickSalePendingEntity q
            JOIN q.detalleVenta dv
            JOIN dv.venta v
            WHERE v.companyId = :companyId
              AND q.estado = 'EN_ESPERA'
            """)
    long countPendingByCompanyId(@Param("companyId") Long companyId);
}
