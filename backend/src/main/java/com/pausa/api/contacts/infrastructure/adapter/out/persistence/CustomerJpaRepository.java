package com.pausa.api.contacts.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CustomerJpaRepository extends JpaRepository<CustomerEntity, Long> {

    Optional<CustomerEntity> findByIdAndCompanyId(Long id, Long companyId);

    @Query("""
            SELECT c FROM CustomerEntity c
            WHERE c.companyId = :companyId
              AND (:includeHidden = TRUE OR c.visible = TRUE)
              AND (:soloConDeuda = FALSE OR c.saldoActual > 0)
              AND (:q IS NULL OR :q = ''
                   OR LOWER(c.nombre) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR (c.telefono IS NOT NULL AND LOWER(c.telefono) LIKE LOWER(CONCAT('%', :q, '%'))))
            ORDER BY c.saldoActual DESC, c.nombre ASC
            """)
    List<CustomerEntity> search(
            @Param("companyId") Long companyId,
            @Param("q") String q,
            @Param("soloConDeuda") boolean soloConDeuda,
            @Param("includeHidden") boolean includeHidden
    );
}
