package com.pausa.api.shifts.infrastructure.adapter.out.persistence;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ShiftJpaRepository extends JpaRepository<ShiftEntity, Long> {

    Optional<ShiftEntity> findByCompanyIdAndUserIdAndEstado(Long companyId, Long userId, String estado);

    Optional<ShiftEntity> findFirstByCompanyIdAndEstadoOrderByFechaAperturaDesc(Long companyId, String estado);

    Optional<ShiftEntity> findByIdAndCompanyId(Long id, Long companyId);

    List<ShiftEntity> findAllByJornadaIdOrderByFechaAperturaAsc(Long jornadaId);

    List<ShiftEntity> findAllByCompanyIdOrderByFechaAperturaDesc(Long companyId);

    Page<ShiftEntity> findAllByCompanyIdOrderByFechaAperturaDesc(Long companyId, Pageable pageable);
}
