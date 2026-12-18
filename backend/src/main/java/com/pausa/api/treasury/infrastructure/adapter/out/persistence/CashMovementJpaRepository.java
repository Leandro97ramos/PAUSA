package com.pausa.api.treasury.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface CashMovementJpaRepository extends JpaRepository<CashMovementEntity, Long> {

    List<CashMovementEntity> findAllByCajaSesionIdOrderByFechaMovimientoDesc(Long cajaSesionId);

    @Query("""
            SELECT COALESCE(SUM(m.monto), 0)
            FROM CashMovementEntity m
            WHERE m.cajaSesionId = :cajaSesionId
              AND m.esIngreso = :esIngreso
            """)
    BigDecimal sumByCajaSesionIdAndEsIngreso(
            @Param("cajaSesionId") Long cajaSesionId,
            @Param("esIngreso") boolean esIngreso
    );
}
