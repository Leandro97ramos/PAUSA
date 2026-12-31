package com.pausa.api.sales.infrastructure.adapter.out.persistence;

import com.pausa.api.config.domain.port.out.ConfigLookupPort;
import com.pausa.api.inventory.domain.port.out.PosInventoryPort;
import com.pausa.api.sales.domain.model.QuickSalePending;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SalePersistenceAdapterTest {

    @Mock
    private SaleJpaRepository saleJpaRepository;
    @Mock
    private SaleDetailJpaRepository saleDetailJpaRepository;
    @Mock
    private QuickSalePendingJpaRepository quickSalePendingJpaRepository;
    @Mock
    private SaleReturnJpaRepository saleReturnJpaRepository;
    @Mock
    private ConfigLookupPort configLookupPort;
    @Mock
    private PosInventoryPort posInventoryPort;
    @Mock
    private NamedParameterJdbcTemplate jdbc;

    @Test
    void findByCompanyAndOptionalStatus_populatesCombinedPaymentMethodsFromPagosVentaJoin() throws Exception {
        SaleEntity saleEntity = new SaleEntity();
        saleEntity.setId(901L);
        saleEntity.setCompanyId(1L);
        saleEntity.setFecha(Instant.parse("2026-12-30T15:00:00Z"));

        SaleDetailEntity detailEntity = new SaleDetailEntity();
        detailEntity.setId(501L);
        detailEntity.setVenta(saleEntity);
        detailEntity.setDescripcionManual("Varios F10");
        detailEntity.setEsRapido(true);

        QuickSalePendingEntity quickEntity = new QuickSalePendingEntity();
        quickEntity.setId(40L);
        quickEntity.setDetalleVenta(detailEntity);
        quickEntity.setMontoOriginal(new BigDecimal("3500.0000"));
        quickEntity.setSaldoPendiente(new BigDecimal("3500.0000"));
        quickEntity.setEstado("EN_ESPERA");

        when(quickSalePendingJpaRepository.findByCompanyAndOptionalStatus(1L, true, "EN_ESPERA"))
                .thenReturn(List.of(quickEntity));

        doAnswer(inv -> {
            RowCallbackHandler handler = inv.getArgument(2);
            ResultSet rs = mock(ResultSet.class);
            when(rs.getLong("venta_id")).thenReturn(901L);
            when(rs.getString("metodo_codigo")).thenReturn("EFECTIVO", "TRANSFERENCIA");
            when(rs.getString("metodo_nombre")).thenReturn("Efectivo", "Transferencia");
            when(rs.getBigDecimal("monto")).thenReturn(
                    new BigDecimal("2000.00"),
                    new BigDecimal("1500.00")
            );
            handler.processRow(rs);
            handler.processRow(rs);
            return null;
        }).when(jdbc).query(anyString(), any(MapSqlParameterSource.class), any(RowCallbackHandler.class));

        SalePersistenceAdapter adapter = new SalePersistenceAdapter(
                saleJpaRepository,
                saleDetailJpaRepository,
                quickSalePendingJpaRepository,
                saleReturnJpaRepository,
                configLookupPort,
                posInventoryPort,
                jdbc
        );

        List<QuickSalePending> results = adapter.findByCompanyAndOptionalStatus(1L, "EN_ESPERA");

        assertThat(results).hasSize(1);
        QuickSalePending q = results.get(0);
        assertThat(q.ventaId()).isEqualTo(901L);
        assertThat(q.mediosPago()).hasSize(2);
        assertThat(q.mediosPago().get(0)).isEqualTo(
                new QuickSalePending.PaymentMethodSummary("EFECTIVO", "Efectivo", new BigDecimal("2000.0000"))
        );
        assertThat(q.mediosPago().get(1)).isEqualTo(
                new QuickSalePending.PaymentMethodSummary("TRANSFERENCIA", "Transferencia", new BigDecimal("1500.0000"))
        );

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<MapSqlParameterSource> paramsCaptor = ArgumentCaptor.forClass(MapSqlParameterSource.class);
        verify(jdbc).query(sqlCaptor.capture(), paramsCaptor.capture(), any(RowCallbackHandler.class));
        assertThat(sqlCaptor.getValue())
                .contains("FROM pagos_venta")
                .contains("JOIN configuracion_detalle");
        assertThat(paramsCaptor.getValue().getValue("ventaIds")).isEqualTo(List.of(901L));
    }
}
