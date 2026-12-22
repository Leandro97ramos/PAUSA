package com.pausa.api.treasury.domain.port.out;

import com.pausa.api.treasury.domain.model.SafeBoxWithdrawal;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface SafeBoxWithdrawalRepositoryPort {

    SafeBoxWithdrawal save(SafeBoxWithdrawal withdrawal);

    Optional<SafeBoxWithdrawal> findByIdAndCompanyId(Long id, Long companyId);

    Optional<Long> findCompanyIdByCajaSesionId(Long cajaSesionId);

    List<SafeBoxWithdrawal> findByCompany(Long companyId, String syncStatus, Long cajaSesionId);

    List<SafeBoxWithdrawal> findPendingForBackgroundSync(int limit);

    BigDecimal sumMontoByCompanyId(Long companyId);

    BigDecimal sumMontoByCajaSesionId(Long cajaSesionId);
}
