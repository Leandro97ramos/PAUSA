package com.pausa.api.shifts.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BusinessDayJpaRepository extends JpaRepository<BusinessDayEntity, Long> {

    Optional<BusinessDayEntity> findByCompanyIdAndEstado(Long companyId, String estado);

    Optional<BusinessDayEntity> findByIdAndCompanyId(Long id, Long companyId);

    Optional<BusinessDayEntity> findFirstByCompanyIdAndEstadoOrderByFechaCierreDesc(Long companyId, String estado);

    List<BusinessDayEntity> findAllByCompanyIdOrderByFechaAperturaDesc(Long companyId);
}
