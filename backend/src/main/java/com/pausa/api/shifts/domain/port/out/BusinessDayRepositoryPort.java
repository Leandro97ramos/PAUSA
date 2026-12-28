package com.pausa.api.shifts.domain.port.out;

import com.pausa.api.shifts.domain.model.BusinessDay;

import java.util.List;
import java.util.Optional;

public interface BusinessDayRepositoryPort {

    Optional<BusinessDay> findOpenByCompanyId(Long companyId);

    Optional<BusinessDay> findByIdAndCompanyId(Long id, Long companyId);

    Optional<BusinessDay> findLatestClosedByCompanyId(Long companyId);

    List<BusinessDay> findAllByCompanyIdOrderByFechaAperturaDesc(Long companyId);

    BusinessDay save(BusinessDay businessDay);
}
