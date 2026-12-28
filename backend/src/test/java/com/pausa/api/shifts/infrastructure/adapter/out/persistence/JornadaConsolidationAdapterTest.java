package com.pausa.api.shifts.infrastructure.adapter.out.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Verifica que las queries SQL nativas de JornadaConsolidationAdapter respeten exactamente
 * las columnas y JOINs del esquema V1 (sin filtrar company_id en tablas que no lo tienen).
 */
@ExtendWith(MockitoExtension.class)
class JornadaConsolidationAdapterTest {

    @Mock
    private NamedParameterJdbcTemplate jdbc;

    @Test
    void countPendingQuickSales_joinsDetalleVentasAndVentasForCompanyId() {
        var adapter = new JornadaConsolidationAdapter(jdbc);
        when(jdbc.queryForObject(anyString(), any(SqlParameterSource.class), eq(Long.class))).thenReturn(3L);

        long count = adapter.countPendingQuickSales(1L);

        assertEquals(3L, count);
        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        verify(jdbc).queryForObject(sqlCaptor.capture(), any(SqlParameterSource.class), eq(Long.class));
        String sql = sqlCaptor.getValue();
        assertTrue(sql.contains("JOIN detalle_ventas dv ON dv.id = vrp.detalle_venta_id"));
        assertTrue(sql.contains("JOIN ventas v ON v.id = dv.venta_id"));
        assertTrue(sql.contains("WHERE v.company_id = :companyId"));
        assertFalse(sql.contains("vrp.company_id"));
    }

    @Test
    void countPendingSafeBoxSyncs_joinsCajaSesionesForCompanyId() {
        var adapter = new JornadaConsolidationAdapter(jdbc);
        when(jdbc.queryForObject(anyString(), any(SqlParameterSource.class), eq(Long.class))).thenReturn(2L);

        long count = adapter.countPendingSafeBoxSyncs(1L);

        assertEquals(2L, count);
        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        verify(jdbc).queryForObject(sqlCaptor.capture(), any(SqlParameterSource.class), eq(Long.class));
        String sql = sqlCaptor.getValue();
        assertTrue(sql.contains("JOIN caja_sesiones cs ON cs.id = r.caja_sesion_id"));
        assertTrue(sql.contains("WHERE cs.company_id = :companyId"));
        assertFalse(sql.contains("r.company_id"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void calculateMetrics_usesValidJoinsWithoutNonExistentCompanyIdColumns() {
        var adapter = new JornadaConsolidationAdapter(jdbc);
        when(jdbc.queryForObject(anyString(), any(SqlParameterSource.class), eq(Long.class))).thenReturn(0L);
        when(jdbc.query(anyString(), any(SqlParameterSource.class), any(RowMapper.class))).thenReturn(List.of());
        when(jdbc.queryForObject(anyString(), any(SqlParameterSource.class), eq(BigDecimal.class))).thenReturn(BigDecimal.TEN);

        var metrics = adapter.calculateMetrics(1L, List.of(10L, 11L));

        assertEquals(BigDecimal.TEN, metrics.totalIngresosCaja());
        assertEquals(BigDecimal.TEN, metrics.totalEgresosCaja());
        assertEquals(BigDecimal.TEN, metrics.totalRetirosCajaFuerte());

        ArgumentCaptor<String> decimalSqls = ArgumentCaptor.forClass(String.class);
        verify(jdbc, times(3)).queryForObject(decimalSqls.capture(), any(SqlParameterSource.class), eq(BigDecimal.class));
        for (String sql : decimalSqls.getAllValues()) {
            assertTrue(sql.contains("JOIN caja_sesiones cs"));
            assertTrue(sql.contains("cs.company_id = :companyId"));
        }
    }
}
