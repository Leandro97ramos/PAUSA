package com.pausa.api.sales.domain.port.in;

import com.pausa.api.sales.domain.model.Sale;
import com.pausa.api.sales.domain.model.SaleReturn;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public interface SalesQueryUseCase {

    record SaleSearchFilter(
            Boolean soloTurnoActual,
            String estado,
            Instant desde,
            Instant hasta
    ) {
    }

    record PagedSales(
            List<Sale> items,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {
    }

    record SaleFullDetail(
            Sale sale,
            List<SaleReturn> devoluciones,
            Map<Long, BigDecimal> cantidadesDevueltasPorDetalle
    ) {
    }

    PagedSales listSales(SaleSearchFilter filter, int page, int size);

    SaleFullDetail getSaleDetail(Long saleId);
}
