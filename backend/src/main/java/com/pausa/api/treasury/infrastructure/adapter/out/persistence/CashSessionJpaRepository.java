package com.pausa.api.treasury.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CashSessionJpaRepository extends JpaRepository<CashSessionEntity, Long> {

    Optional<CashSessionEntity> findByTurnoId(Long turnoId);
}
