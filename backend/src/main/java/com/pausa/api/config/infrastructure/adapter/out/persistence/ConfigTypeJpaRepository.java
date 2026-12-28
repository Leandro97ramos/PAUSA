package com.pausa.api.config.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ConfigTypeJpaRepository extends JpaRepository<ConfigTypeEntity, Long> {

    Optional<ConfigTypeEntity> findByNameIgnoreCase(String name);

    List<ConfigTypeEntity> findAllByOrderByIdAsc();
}
