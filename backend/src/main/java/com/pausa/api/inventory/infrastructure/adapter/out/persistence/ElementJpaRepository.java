package com.pausa.api.inventory.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ElementJpaRepository extends JpaRepository<ElementEntity, Long> {

    Optional<ElementEntity> findByCodigoBarras(String codigoBarras);

    boolean existsByCodigoBarras(String codigoBarras);

    boolean existsByCodigoBarrasAndIdNot(String codigoBarras, Long id);

    @Query("SELECT e.codigoBarras FROM ElementEntity e WHERE e.codigoBarras LIKE CONCAT(:prefix, '%')")
    List<String> findCodigoBarrasByPrefix(@Param("prefix") String prefix);
}
