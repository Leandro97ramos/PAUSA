package com.pausa.api.contacts.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SupplierJpaRepository extends JpaRepository<SupplierEntity, Long> {

    Optional<SupplierEntity> findByIdAndCompanyId(Long id, Long companyId);

    @Query("""
            SELECT s FROM SupplierEntity s
            WHERE s.companyId = :companyId
              AND (:includeHidden = TRUE OR s.visible = TRUE)
              AND (:q IS NULL OR :q = ''
                   OR LOWER(s.nombre) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR (s.cuit IS NOT NULL AND LOWER(s.cuit) LIKE LOWER(CONCAT('%', :q, '%')))
                   OR (s.telefono IS NOT NULL AND LOWER(s.telefono) LIKE LOWER(CONCAT('%', :q, '%'))))
            ORDER BY s.nombre ASC
            """)
    List<SupplierEntity> search(
            @Param("companyId") Long companyId,
            @Param("q") String q,
            @Param("includeHidden") boolean includeHidden
    );
}
