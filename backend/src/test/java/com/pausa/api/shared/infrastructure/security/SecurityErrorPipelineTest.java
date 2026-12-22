package com.pausa.api.shared.infrastructure.security;

import com.pausa.api.reports.domain.port.in.ReportsQueryUseCase;
import com.pausa.api.reports.infrastructure.adapter.in.web.ReportController;
import com.pausa.api.shared.infrastructure.adapter.in.web.GlobalExceptionHandler;
import jakarta.servlet.DispatcherType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ReportController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, GlobalExceptionHandler.class})
class SecurityErrorPipelineTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private ReportsQueryUseCase reportsQueryUseCase;

    @Test
    void shouldNotReturn401AuthRequiredWhenAuthenticatedRequestThrowsRuntimeOrIntegrityException() throws Exception {
        String adminToken = jwtService.generateToken(
                new AuthenticatedUser(1L, 1L, "admin", "Administrador", "ADMIN")
        );

        when(reportsQueryUseCase.getStockValuation())
                .thenThrow(new DataIntegrityViolationException("unique_lista_prod"))
                .thenThrow(new RuntimeException("Falla SQL simulada"));

        mockMvc.perform(get("/api/v1/reportes/valorizacion-stock")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DATA_INTEGRITY_ERROR"));

        mockMvc.perform(get("/api/v1/reportes/valorizacion-stock")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"));
    }

    @Test
    void shouldPermitErrorDispatcherWithoutMaskingAs401AuthRequired() throws Exception {
        mockMvc.perform(get("/error").with(req -> {
                    req.setDispatcherType(DispatcherType.ERROR);
                    return req;
                }))
                .andExpect(result -> org.assertj.core.api.Assertions.assertThat(result.getResponse().getStatus())
                        .isNotEqualTo(401));
    }
}
