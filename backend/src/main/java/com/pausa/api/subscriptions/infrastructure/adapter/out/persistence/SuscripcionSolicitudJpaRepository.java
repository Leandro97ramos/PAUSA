package com.pausa.api.subscriptions.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SuscripcionSolicitudJpaRepository extends JpaRepository<SuscripcionSolicitudEntity, Long> {

    Optional<SuscripcionSolicitudEntity> findByIdAndCompanyId(Long id, Long companyId);

    List<SuscripcionSolicitudEntity> findAllByCompanyIdOrderByCreatedAtDescIdDesc(Long companyId);

    boolean existsByCompanyIdAndTipoAndEstado(Long companyId, String tipo, String estado);
}
