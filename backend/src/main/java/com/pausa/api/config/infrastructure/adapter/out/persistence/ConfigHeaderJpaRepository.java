package com.pausa.api.config.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ConfigHeaderJpaRepository extends JpaRepository<ConfigHeaderEntity, Long> {

    Optional<ConfigHeaderEntity> findByCodeIgnoreCase(String code);

    List<ConfigHeaderEntity> findAllByVisibleTrueOrderByIdAsc();
}
