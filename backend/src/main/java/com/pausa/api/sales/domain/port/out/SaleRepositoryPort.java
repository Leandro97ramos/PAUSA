package com.pausa.api.sales.domain.port.out;

import com.pausa.api.sales.domain.model.Sale;
import com.pausa.api.sales.domain.port.in.SalesQueryUseCase;

import java.time.Instant;
import java.util.Optional;

public interface SaleRepositoryPort {

    Sale save(Sale sale);

    Sale updateStatus(Long saleId, Sale.SaleStatus newStatus);

    Optional<Sale> findByIdAndCompanyId(Long saleId, Long companyId);

    SalesQueryUseCase.PagedSales search(
            Long companyId,
            Long turnoId,
            String estado,
            Instant desde,
            Instant hasta,
            int page,
            int size
    );
}
