package com.pausa.api.reports.domain.port.out;

import com.pausa.api.reports.domain.model.SalesSummaryReport;
import com.pausa.api.reports.domain.model.StockValuationReport;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public interface AnalyticsRepositoryPort {

    record RawPaymentMethodTotal(
            Long metodoPagoConfigId,
            String codigo,
            String nombre,
            BigDecimal totalRecaudado,
            long cantidadOperaciones
    ) {
    }

    record RawTopProductRow(
            Long productoId,
            String codigoBarras,
            String nombre,
            String categoriaNombre,
            BigDecimal unidadesVendidas,
            BigDecimal ingresosNetos,
            BigDecimal costoHistoricoTotal
    ) {
    }

    List<SalesSummaryReport.DailySalesPoint> queryDailySalesAndProfit(
            Long companyId,
            Instant desde,
            Instant hasta,
            Long turnoId,
            Long userId
    );

    List<RawPaymentMethodTotal> queryPaymentMethodTotals(
            Long companyId,
            Instant desde,
            Instant hasta,
            Long turnoId,
            Long userId
    );

    StockValuationReport queryStockValuation(Long companyId);

    List<RawTopProductRow> queryTopProducts(
            Long companyId,
            Instant desde,
            Instant hasta,
            Long turnoId,
            Long userId,
            int limit
    );
}
