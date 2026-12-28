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
        public SaleSearchFilter(Boolean soloTurnoActual, String estado, Instant desde, Instant hasta) {
            this(soloTurnoActual, null, null, null, null, estado, null, null, null, desde, hasta);
        }
    }

    record PagedSales(
            List<Sale> items,
            int page,
            int size,
            long totalElements,
            int totalPages,
            BigDecimal totalMonto
    ) {
        public PagedSales(
                List<Sale> items,
                int page,
                int size,
                long totalElements,
                int totalPages
        ) {
            this(items, page, size, totalElements, totalPages, BigDecimal.ZERO);
        }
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
