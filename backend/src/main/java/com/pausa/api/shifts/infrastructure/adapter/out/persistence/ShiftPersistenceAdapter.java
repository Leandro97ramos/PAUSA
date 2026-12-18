package com.pausa.api.shifts.infrastructure.adapter.out.persistence;

import com.pausa.api.shifts.domain.model.Shift;
import com.pausa.api.shifts.domain.port.out.ShiftRepositoryPort;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class ShiftPersistenceAdapter implements ShiftRepositoryPort {

    private final ShiftJpaRepository shiftJpaRepository;

    public ShiftPersistenceAdapter(ShiftJpaRepository shiftJpaRepository) {
        this.shiftJpaRepository = shiftJpaRepository;
    }

    @Override
    public Optional<Shift> findOpenByCompanyAndUser(Long companyId, Long userId) {
        return shiftJpaRepository.findByCompanyIdAndUserIdAndEstado(companyId, userId, "ABIERTO")
                .map(this::toDomain);
    }

    @Override
    public Optional<Shift> findByIdAndCompanyId(Long id, Long companyId) {
        return shiftJpaRepository.findByIdAndCompanyId(id, companyId).map(this::toDomain);
    }

    @Override
    public Shift save(Shift shift) {
        ShiftEntity entity = shift.id() != null
                ? shiftJpaRepository.findById(shift.id()).orElseGet(ShiftEntity::new)
                : new ShiftEntity();

        entity.setCompanyId(shift.companyId());
        entity.setUserId(shift.userId());
        entity.setTipoTurnoConfigId(shift.tipoTurnoConfigId());
        entity.setFechaApertura(shift.fechaApertura());
        entity.setFechaCierre(shift.fechaCierre());
        entity.setEstado(shift.estado().name());
        entity.setObservaciones(shift.observaciones());

        return toDomain(shiftJpaRepository.save(entity));
    }

    @Override
    public PagedShifts findHistoryByCompany(Long companyId, int page, int size) {
        Page<ShiftEntity> result = shiftJpaRepository.findAllByCompanyIdOrderByFechaAperturaDesc(
                companyId, PageRequest.of(page, size)
        );
        return new PagedShifts(
                result.getContent().stream().map(this::toDomain).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    private Shift toDomain(ShiftEntity e) {
        return new Shift(
                e.getId(),
                e.getCompanyId(),
                e.getUserId(),
                e.getTipoTurnoConfigId(),
                e.getFechaApertura(),
                e.getFechaCierre(),
                Shift.ShiftStatus.valueOf(e.getEstado()),
                e.getObservaciones()
        );
    }
}
