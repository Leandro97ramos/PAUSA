package com.pausa.api.inventory.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ElementJpaRepository extends JpaRepository<ElementEntity, Long> {

    Optional<ElementEntity> findByCodigoBarras(String codigoBarras);

    boolean existsByCodigoBarrasAndIdNot(String codigoBarras, Long id);
}
