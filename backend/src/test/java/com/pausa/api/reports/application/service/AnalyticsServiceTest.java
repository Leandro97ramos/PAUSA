package com.pausa.api.reports.application.service;

import com.pausa.api.reports.domain.model.SalesSummaryReport;
import com.pausa.api.reports.domain.port.in.ReportsQueryUseCase;
import com.pausa.api.reports.domain.port.out.AnalyticsRepositoryPort;
import com.pausa.api.shared.domain.port.out.CurrentUserPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceTest {

    @Mock
    private AnalyticsRepositoryPort analyticsRepository;
    @Mock
    private CurrentUserPort currentUserPort;

    private AnalyticsService analyticsService;

    @BeforeEach
    void setUp() {
        analyticsService = new AnalyticsService(analyticsRepository, currentUserPort);
    }

    @Test
    void shouldEnforce_RN_REP_02_denyAccessToNonAdminUsers() {
        when(currentUserPort.isAdmin()).thenReturn(false);

        assertThatThrownBy(() -> analyticsService.getSalesSummary(
                new ReportsQueryUseCase.ReportDateFilter(null, null, null, null)
        )).isInstanceOf(AccessDeniedException.class);

        assertThatThrownBy(() -> analyticsService.getStockValuation())
                .isInstanceOf(AccessDeniedException.class);

        verifyNoInteractions(analyticsRepository);
    }

    @Test
    void shouldEnforce_RN_REP_01_computeGrossProfitAndMarginFromHistoricalCostSnapshots() {
        when(currentUserPort.isAdmin()).thenReturn(true);
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);

        when(analyticsRepository.queryDailySalesAndProfit(eq(1L), any(Instant.class), any(Instant.class), any(), any()))
                .thenReturn(List.of(
                        new SalesSummaryReport.DailySalesPoint(
                                LocalDate.of(2026, 12, 20),
                                new BigDecimal("100000.0000"),
                                new BigDecimal("60000.0000"),
                                new BigDecimal("40000.0000"),
                                25L
                        ),
                        new SalesSummaryReport.DailySalesPoint(
                                LocalDate.of(2026, 12, 21),
                                new BigDecimal("50000.0000"),
                                new BigDecimal("30000.0000"),
                                new BigDecimal("20000.0000"),
                                15L
                        )
                ));

        when(analyticsRepository.queryPaymentMethodTotals(eq(1L), any(Instant.class), any(Instant.class), any(), any()))
                .thenReturn(List.of(
                        new AnalyticsRepositoryPort.RawPaymentMethodTotal(12L, "EFECTIVO", "Efectivo", new BigDecimal("90000.0000"), 24L),
                        new AnalyticsRepositoryPort.RawPaymentMethodTotal(13L, "TRANSFERENCIA", "Transferencia", new BigDecimal("60000.0000"), 16L)
                ));

        var report = analyticsService.getSalesSummary(new ReportsQueryUseCase.ReportDateFilter(
                Instant.parse("2026-12-01T00:00:00Z"),
                Instant.parse("2026-12-31T23:59:59Z"),
                null,
                null
        ));

        assertThat(report.kpis().totalVentasNetas()).isEqualByComparingTo("150000.00");
        assertThat(report.kpis().costoMercaderia()).isEqualByComparingTo("90000.00");
        assertThat(report.kpis().gananciaBruta()).isEqualByComparingTo("60000.00");
        assertThat(report.kpis().margenPromedioPorcentaje()).isEqualByComparingTo("40.00");
        assertThat(report.kpis().cantidadOperaciones()).isEqualTo(40L);
        assertThat(report.kpis().ticketPromedio()).isEqualByComparingTo("3750.00");

        assertThat(report.mediosPago()).hasSize(2);
        assertThat(report.mediosPago().get(0).porcentaje()).isEqualByComparingTo("60.00");
        assertThat(report.mediosPago().get(1).porcentaje()).isEqualByComparingTo("40.00");
    }
}
