package com.pausa.api.sales.domain.port.out;

import com.pausa.api.sales.domain.model.Sale;
import com.pausa.api.sales.domain.port.in.SalesQueryUseCase;

import java.time.Instant;
import java.util.Optional;

public interface SaleRepositoryPort {

    record SaleQueryCriteria(
            Long companyId,
            Long turnoId,
            Long jornadaId,
            Long empleadoId,
            Long metodoPagoId,
            String estado,
            String q,
            Boolean conDevolucion,
            Boolean conF10,
            Instant desde,
            Instant hasta
    ) {
    }

    Sale save(Sale sale);

    Sale updateStatus(Long saleId, Sale.SaleStatus newStatus);

    Optional<Sale> findByIdAndCompanyId(Long saleId, Long companyId);

    SalesQueryUseCase.PagedSales search(SaleQueryCriteria criteria, int page, int size);

    default SalesQueryUseCase.PagedSales search(
            Long companyId,
            Long turnoId,
            String estado,
            Instant desde,
            Instant hasta,
            int page,
            int size
    ) {
        return search(
                new SaleQueryCriteria(companyId, turnoId, null, null, null, estado, null, null, null, desde, hasta),
                page,
                size
        );
    }
}
