package com.pausa.api.reports.domain.port.in;

import com.pausa.api.reports.domain.model.SalesSummaryReport;
import com.pausa.api.reports.domain.model.StockValuationReport;
import com.pausa.api.reports.domain.model.TopProductRankingItem;

import java.time.Instant;
import java.util.List;

public interface ReportsQueryUseCase {

    record ReportDateFilter(
            Instant desde,
            Instant hasta,
            Long turnoId,
            Long userId
    ) {
    }

    SalesSummaryReport getSalesSummary(ReportDateFilter filter);

    StockValuationReport getStockValuation();

    List<TopProductRankingItem> getTopProducts(ReportDateFilter filter, int limit);

    List<SalesSummaryReport.PaymentMethodBreakdown> getPaymentMethodsBreakdown(ReportDateFilter filter);
}
