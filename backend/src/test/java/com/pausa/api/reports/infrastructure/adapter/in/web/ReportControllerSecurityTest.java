package com.pausa.api.reports.infrastructure.adapter.in.web;

import com.pausa.api.reports.domain.model.SalesSummaryReport;
import com.pausa.api.reports.domain.model.StockValuationReport;
import com.pausa.api.reports.domain.port.in.ReportsQueryUseCase;
import com.pausa.api.shared.infrastructure.adapter.in.web.GlobalExceptionHandler;
import com.pausa.api.shared.infrastructure.security.AuthenticatedUser;
import com.pausa.api.shared.infrastructure.security.JwtAuthenticationFilter;
import com.pausa.api.shared.infrastructure.security.JwtService;
import com.pausa.api.shared.infrastructure.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ReportController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, GlobalExceptionHandler.class})
class ReportControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private ReportsQueryUseCase reportsQueryUseCase;

    @Test
    void shouldEnforce_RN_REP_02_return401WithoutJwtAnd403ForCajeroRole() throws Exception {
        mockMvc.perform(get("/api/v1/reportes/resumen"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_REQUIRED"));

        String cajeroToken = jwtService.generateToken(
                new AuthenticatedUser(2L, 1L, "cajero1", "Cajero Turno", "CAJERO")
        );

        mockMvc.perform(get("/api/v1/reportes/resumen")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + cajeroToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mockMvc.perform(get("/api/v1/reportes/valorizacion-stock")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + cajeroToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldAllowAdminRoleToQueryReports_RN_REP_02() throws Exception {
        String adminToken = jwtService.generateToken(
                new AuthenticatedUser(1L, 1L, "admin", "Administrador", "ADMIN")
        );

        when(reportsQueryUseCase.getStockValuation()).thenReturn(new StockValuationReport(
                new BigDecimal("450000.0000"),
                new BigDecimal("680000.0000"),
                new BigDecimal("230000.0000"),
                120L,
                8L,
                3L,
                2L,
                13L,
                List.of()
        ));

        when(reportsQueryUseCase.getSalesSummary(any())).thenReturn(new SalesSummaryReport(
                Instant.parse("2026-12-01T00:00:00Z"),
                Instant.parse("2026-12-31T23:59:59Z"),
                null,
                null,
                new SalesSummaryReport.SalesKpis(
                        new BigDecimal("250000.0000"),
                        new BigDecimal("150000.0000"),
                        new BigDecimal("100000.0000"),
                        new BigDecimal("40.00"),
                        new BigDecimal("5000.0000"),
                        50L
                ),
                List.of(),
                List.of()
        ));

        mockMvc.perform(get("/api/v1/reportes/valorizacion-stock")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.capital_a_costo").value(450000.0))
                .andExpect(jsonPath("$.productos_stock_negativo").value(2));

        mockMvc.perform(get("/api/v1/reportes/resumen")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kpis.ganancia_bruta").value(100000.0));
    }
}
