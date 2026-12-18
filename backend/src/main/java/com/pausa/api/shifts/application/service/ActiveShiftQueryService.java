package com.pausa.api.shifts.application.service;

import com.pausa.api.shared.domain.exception.ForbiddenOperationException;
import com.pausa.api.shifts.domain.port.out.ActiveShiftPort;
import com.pausa.api.shifts.domain.port.out.ShiftRepositoryPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Implementación sin ciclos de ActiveShiftPort (RN-TUR-01) para consumo por Tesorería y POS.
 */
@Service
@Transactional(readOnly = true)
public class ActiveShiftQueryService implements ActiveShiftPort {

    private final ShiftRepositoryPort shiftRepository;

    public ActiveShiftQueryService(ShiftRepositoryPort shiftRepository) {
        this.shiftRepository = shiftRepository;
    }

    @Override
    public Optional<ActiveShiftInfo> findOpenShift(Long companyId, Long userId) {
        return shiftRepository.findOpenByCompanyAndUser(companyId, userId)
                .map(s -> new ActiveShiftInfo(
                        s.id(),
                        s.companyId(),
                        s.userId(),
                        s.tipoTurnoConfigId(),
                        s.fechaApertura()
                ));
    }

    @Override
    public ActiveShiftInfo requireOpenShift(Long companyId, Long userId) {
        return findOpenShift(companyId, userId)
                .orElseThrow(() -> new ForbiddenOperationException(
                        "TUR_SHIFT_REQUIRED",
                        "Operación rechazada: no existe un turno ABIERTO para el operador actual (RN-TUR-01)"
                ));
    }
}
