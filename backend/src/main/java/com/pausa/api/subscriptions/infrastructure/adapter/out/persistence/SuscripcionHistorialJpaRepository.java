package com.pausa.api.subscriptions.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SuscripcionHistorialJpaRepository extends JpaRepository<SuscripcionHistorialEntity, Long> {

    List<SuscripcionHistorialEntity> findAllByCompanyIdOrderByCreatedAtDescIdDesc(Long companyId);
}
