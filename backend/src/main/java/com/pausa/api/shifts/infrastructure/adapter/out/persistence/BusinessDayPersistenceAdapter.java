package com.pausa.api.shifts.infrastructure.adapter.out.persistence;

import com.pausa.api.shifts.domain.model.BusinessDay;
import com.pausa.api.shifts.domain.port.out.BusinessDayRepositoryPort;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
public class BusinessDayPersistenceAdapter implements BusinessDayRepositoryPort {

    private final BusinessDayJpaRepository jpaRepository;

    public BusinessDayPersistenceAdapter(BusinessDayJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public Optional<BusinessDay> findOpenByCompanyId(Long companyId) {
        return jpaRepository.findByCompanyIdAndEstado(companyId, "ABIERTA").map(this::toDomain);
    }

    @Override
    public Optional<BusinessDay> findByIdAndCompanyId(Long id, Long companyId) {
        return jpaRepository.findByIdAndCompanyId(id, companyId).map(this::toDomain);
    }

    @Override
    public Optional<BusinessDay> findLatestClosedByCompanyId(Long companyId) {
        return jpaRepository.findFirstByCompanyIdAndEstadoOrderByFechaCierreDesc(companyId, "CERRADA")
                .map(this::toDomain);
    }

    @Override
    public List<BusinessDay> findAllByCompanyIdOrderByFechaAperturaDesc(Long companyId) {
        return jpaRepository.findAllByCompanyIdOrderByFechaAperturaDesc(companyId).stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public BusinessDay save(BusinessDay businessDay) {
        BusinessDayEntity entity = businessDay.id() != null
                ? jpaRepository.findById(businessDay.id()).orElseGet(BusinessDayEntity::new)
                : new BusinessDayEntity();

        entity.setCompanyId(businessDay.companyId());
        entity.setAbiertaPorUserId(businessDay.abiertaPorUserId());
        entity.setCerradaPorUserId(businessDay.cerradaPorUserId());
        entity.setAbiertaPorEmpleadoId(businessDay.abiertaPorEmpleadoId());
        entity.setCerradaPorEmpleadoId(businessDay.cerradaPorEmpleadoId());
        entity.setFechaApertura(businessDay.fechaApertura());
        entity.setFechaCierre(businessDay.fechaCierre());
        entity.setFondoInicial(businessDay.fondoInicial());
        entity.setSaldoFinalConsolidado(businessDay.saldoFinalConsolidado());
        entity.setEstado(businessDay.estado().name());
        entity.setObservaciones(businessDay.observaciones());

        return toDomain(jpaRepository.save(entity));
    }

    private BusinessDay toDomain(BusinessDayEntity e) {
        return new BusinessDay(
                e.getId(),
                e.getCompanyId(),
                e.getAbiertaPorUserId(),
                e.getCerradaPorUserId(),
                e.getAbiertaPorEmpleadoId(),
                e.getCerradaPorEmpleadoId(),
                e.getFechaApertura(),
                e.getFechaCierre(),
                e.getFondoInicial(),
                e.getSaldoFinalConsolidado(),
                BusinessDay.BusinessDayStatus.valueOf(e.getEstado()),
                e.getObservaciones()
        );
    }
}
