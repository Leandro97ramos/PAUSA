package com.pausa.api.reports.application.service;

import com.pausa.api.reports.domain.model.SalesSummaryReport;
import com.pausa.api.reports.domain.model.StockValuationReport;
import com.pausa.api.reports.domain.model.TopProductRankingItem;
import com.pausa.api.reports.domain.port.in.ReportsQueryUseCase;
import com.pausa.api.reports.domain.port.out.AnalyticsRepositoryPort;
import com.pausa.api.shared.domain.exception.DomainException;
import com.pausa.api.shared.domain.port.out.CurrentUserPort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class AnalyticsService implements ReportsQueryUseCase {

    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");

    private final AnalyticsRepositoryPort analyticsRepository;
    private final CurrentUserPort currentUserPort;

    public AnalyticsService(
            AnalyticsRepositoryPort analyticsRepository,
            CurrentUserPort currentUserPort
    ) {
        this.analyticsRepository = analyticsRepository;
        this.currentUserPort = currentUserPort;
    }

    @Override
    public SalesSummaryReport getSalesSummary(ReportDateFilter filter) {
        Long companyId = requireAdminAndGetCompanyId();
        NormalizedRange range = normalizeRange(filter);

        List<SalesSummaryReport.DailySalesPoint> dailyPoints = analyticsRepository.queryDailySalesAndProfit(
                companyId,
                range.desde(),
                range.hasta(),
                range.turnoId(),
                range.userId()
        );

        BigDecimal totalVentas = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        BigDecimal totalCosto = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        long totalOps = 0L;

        for (SalesSummaryReport.DailySalesPoint point : dailyPoints) {
            totalVentas = totalVentas.add(nz(point.ventasNetas())).setScale(4, RoundingMode.HALF_UP);
            totalCosto = totalCosto.add(nz(point.costoMercaderia())).setScale(4, RoundingMode.HALF_UP);
            totalOps += point.cantidadOperaciones();
        }

        // RN-REP-01: Ganancia bruta real calculada en O(1) sobre costo_unitario_historico
        BigDecimal gananciaBruta = totalVentas.subtract(totalCosto).setScale(4, RoundingMode.HALF_UP);
        BigDecimal margenPromedio = totalVentas.compareTo(BigDecimal.ZERO) > 0
                ? gananciaBruta.multiply(ONE_HUNDRED).divide(totalVentas, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal ticketPromedio = totalOps > 0
                ? totalVentas.divide(BigDecimal.valueOf(totalOps), 4, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);

        List<SalesSummaryReport.PaymentMethodBreakdown> paymentMethods = buildPaymentBreakdown(companyId, range);

        return new SalesSummaryReport(
                range.desde(),
                range.hasta(),
                range.turnoId(),
                range.userId(),
                new SalesSummaryReport.SalesKpis(
                        totalVentas,
                        totalCosto,
                        gananciaBruta,
                        margenPromedio,
                        ticketPromedio,
                        totalOps
                ),
                dailyPoints,
                paymentMethods
        );
    }

    @Override
    public StockValuationReport getStockValuation() {
        Long companyId = requireAdminAndGetCompanyId();
        return analyticsRepository.queryStockValuation(companyId);
    }

    @Override
    public List<TopProductRankingItem> getTopProducts(ReportDateFilter filter, int limit) {
        Long companyId = requireAdminAndGetCompanyId();
        NormalizedRange range = normalizeRange(filter);
        int safeLimit = Math.min(Math.max(limit, 1), 50);

        return analyticsRepository.queryTopProducts(
                        companyId,
                        range.desde(),
                        range.hasta(),
                        range.turnoId(),
                        range.userId(),
                        safeLimit
                )
                .stream()
                .map(row -> {
                    BigDecimal ingresos = nz(row.ingresosNetos()).setScale(4, RoundingMode.HALF_UP);
                    BigDecimal costo = nz(row.costoHistoricoTotal()).setScale(4, RoundingMode.HALF_UP);
                    BigDecimal ganancia = ingresos.subtract(costo).setScale(4, RoundingMode.HALF_UP);
                    BigDecimal margen = ingresos.compareTo(BigDecimal.ZERO) > 0
                            ? ganancia.multiply(ONE_HUNDRED).divide(ingresos, 2, RoundingMode.HALF_UP)
                            : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                    return new TopProductRankingItem(
                            row.productoId(),
                            row.codigoBarras(),
                            row.nombre(),
                            row.categoriaNombre(),
                            nz(row.unidadesVendidas()).setScale(4, RoundingMode.HALF_UP),
                            ingresos,
                            costo,
                            ganancia,
                            margen
                    );
                })
                .toList();
    }

    @Override
    public List<SalesSummaryReport.PaymentMethodBreakdown> getPaymentMethodsBreakdown(ReportDateFilter filter) {
        Long companyId = requireAdminAndGetCompanyId();
        NormalizedRange range = normalizeRange(filter);
        return buildPaymentBreakdown(companyId, range);
    }

    private List<SalesSummaryReport.PaymentMethodBreakdown> buildPaymentBreakdown(
            Long companyId,
            NormalizedRange range
    ) {
        List<AnalyticsRepositoryPort.RawPaymentMethodTotal> raw = analyticsRepository.queryPaymentMethodTotals(
                companyId,
                range.desde(),
                range.hasta(),
                range.turnoId(),
                range.userId()
        );

        BigDecimal grandTotal = raw.stream()
                .map(r -> nz(r.totalRecaudado()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return raw.stream()
                .map(r -> {
                    BigDecimal monto = nz(r.totalRecaudado()).setScale(4, RoundingMode.HALF_UP);
                    BigDecimal pct = grandTotal.compareTo(BigDecimal.ZERO) > 0
                            ? monto.multiply(ONE_HUNDRED).divide(grandTotal, 2, RoundingMode.HALF_UP)
                            : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                    return new SalesSummaryReport.PaymentMethodBreakdown(
                            r.metodoPagoConfigId(),
                            r.codigo(),
                            r.nombre(),
                            monto,
                            r.cantidadOperaciones(),
                            pct
                    );
                })
                .toList();
    }

    private Long requireAdminAndGetCompanyId() {
        // RN-REP-02: Restricción exclusiva al rol ADMIN
        if (!currentUserPort.isAdmin()) {
            throw new AccessDeniedException("Acceso restringido al rol ADMIN (RN-REP-02)");
        }
        return currentUserPort.getCurrentCompanyId();
    }

    private NormalizedRange normalizeRange(ReportDateFilter filter) {
        Instant now = Instant.now();
        Instant hasta = (filter != null && filter.hasta() != null) ? filter.hasta() : now;
        Instant desde = (filter != null && filter.desde() != null)
                ? filter.desde()
                : hasta.minus(Duration.ofDays(30));

        if (desde.isAfter(hasta)) {
            throw new DomainException("REP_INVALID_DATE_RANGE", "La fecha 'desde' no puede ser posterior a 'hasta'") {};
        }

        return new NormalizedRange(
                desde,
                hasta,
                filter != null ? filter.turnoId() : null,
                filter != null ? filter.userId() : null
        );
    }

    private static BigDecimal nz(BigDecimal v) {
        return v != null ? v : BigDecimal.ZERO;
    }

    private record NormalizedRange(
            Instant desde,
            Instant hasta,
            Long turnoId,
            Long userId
    ) {
    }
}
