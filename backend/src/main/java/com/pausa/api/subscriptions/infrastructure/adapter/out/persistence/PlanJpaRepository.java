package com.pausa.api.subscriptions.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PlanJpaRepository extends JpaRepository<PlanEntity, Long> {

    Optional<PlanEntity> findByCodigoIgnoreCase(String codigo);

    List<PlanEntity> findAllByActivoTrueOrderByIdAsc();

    List<PlanEntity> findAllByOrderByIdAsc();
}
