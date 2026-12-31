package com.pausa.api.subscriptions.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SuscripcionJpaRepository extends JpaRepository<SuscripcionEntity, Long> {

    Optional<SuscripcionEntity> findByCompanyId(Long companyId);

    List<SuscripcionEntity> findAllByOrderByIdAsc();
}
