package com.pausa.api.auth.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface EmployeeJpaRepository extends JpaRepository<EmployeeEntity, Long> {

    Optional<EmployeeEntity> findByIdAndCompanyId(Long id, Long companyId);

    List<EmployeeEntity> findAllByCompanyIdAndVisibleTrueOrderByNombreAsc(Long companyId);

    List<EmployeeEntity> findAllByCompanyIdOrderByNombreAsc(Long companyId);

    long countByCompanyIdAndVisibleTrue(Long companyId);

    @Query("""
            SELECT COUNT(e) > 0 FROM EmployeeEntity e
            WHERE e.companyId = :companyId
              AND e.visible = true
              AND LOWER(TRIM(e.nombre)) = LOWER(TRIM(:nombre))
            """)
    boolean existsVisibleByCompanyIdAndNombreIgnoreCase(
            @Param("companyId") Long companyId,
            @Param("nombre") String nombre
    );

    @Query("""
            SELECT COUNT(e) > 0 FROM EmployeeEntity e
            WHERE e.companyId = :companyId
              AND e.visible = true
              AND e.id <> :id
              AND LOWER(TRIM(e.nombre)) = LOWER(TRIM(:nombre))
            """)
    boolean existsVisibleByCompanyIdAndNombreIgnoreCaseAndIdNot(
            @Param("companyId") Long companyId,
            @Param("nombre") String nombre,
            @Param("id") Long id
    );
}
