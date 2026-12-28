package com.pausa.api.shifts.domain.port.out;

import com.pausa.api.shifts.domain.model.Shift;

import java.util.List;
import java.util.Optional;

public interface ShiftRepositoryPort {

    record PagedShifts(
            List<Shift> items,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {
    }

    Optional<Shift> findOpenByCompanyAndUser(Long companyId, Long userId);

    Optional<Shift> findOpenByCompany(Long companyId);

    Optional<Shift> findByIdAndCompanyId(Long id, Long companyId);

    List<Shift> findAllByJornadaIdOrderByFechaAperturaAsc(Long jornadaId);

    default List<Shift> findAllByCompanyIdOrderByFechaAperturaDesc(Long companyId) {
        return findHistoryByCompany(companyId, 0, Integer.MAX_VALUE).items();
    }

    Shift save(Shift shift);

    default Shift saveAndFlush(Shift shift) {
        return save(shift);
    }

    PagedShifts findHistoryByCompany(Long companyId, int page, int size);
}
