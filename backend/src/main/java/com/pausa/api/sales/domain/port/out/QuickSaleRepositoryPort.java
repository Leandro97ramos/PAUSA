package com.pausa.api.sales.domain.port.out;

import com.pausa.api.sales.domain.model.QuickSalePending;

import java.util.List;
import java.util.Optional;

public interface QuickSaleRepositoryPort {

    QuickSalePending createPending(Long detalleVentaId, java.math.BigDecimal montoOriginal);

    Optional<QuickSalePending> findQuickSaleByIdAndCompanyId(Long id, Long companyId);

    List<QuickSalePending> findByCompanyAndOptionalStatus(Long companyId, String estado);

    QuickSalePending saveReconciliation(QuickSalePending updated);

    long countPendingByCompanyId(Long companyId);
}
