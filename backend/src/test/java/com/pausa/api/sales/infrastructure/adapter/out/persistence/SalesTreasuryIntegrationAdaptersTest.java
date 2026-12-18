package com.pausa.api.sales.infrastructure.adapter.out.persistence;

import com.pausa.api.sales.domain.port.out.QuickSaleRepositoryPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SalesTreasuryIntegrationAdaptersTest {

    @Mock
    private SaleJpaRepository saleJpaRepository;
    @Mock
    private SaleReturnJpaRepository saleReturnJpaRepository;
    @Mock
    private QuickSaleRepositoryPort quickSaleRepositoryPort;

    @Test
    void shouldProvideRealSalesAndCashRefundTotalsToTreasury() {
        when(saleJpaRepository.sumPaymentsByTurnoAndMethodCode(105L, "EFECTIVO"))
                .thenReturn(new BigDecimal("18500.0000"));
        when(saleJpaRepository.sumPaymentsByTurnoAndMethodCode(105L, "TRANSFERENCIA"))
                .thenReturn(new BigDecimal("12000.0000"));
        when(saleJpaRepository.calculateShiftGrossProfit(105L))
                .thenReturn(new BigDecimal("9400.0000"));
        when(saleReturnJpaRepository.sumCashRefundsByTurno(105L))
                .thenReturn(new BigDecimal("1500.0000"));

        var adapter = new SalesExternalCashFlowsAdapter(saleJpaRepository, saleReturnJpaRepository);

        assertThat(adapter.sumVentasEfectivoByTurno(105L)).isEqualByComparingTo("18500.00");
        assertThat(adapter.sumVentasTransferenciaByTurno(105L)).isEqualByComparingTo("12000.00");
        assertThat(adapter.sumGananciaEstimadaByTurno(105L)).isEqualByComparingTo("9400.00");
        assertThat(adapter.sumDevolucionesEfectivoByTurno(105L)).isEqualByComparingTo("1500.00");
    }

    @Test
    void shouldReportNonBlockingQuickSalesWarningOnShiftClose_RN_TUR_05() {
        when(quickSaleRepositoryPort.countPendingByCompanyId(1L)).thenReturn(3L);

        var warningsAdapter = new QuickSalesPendingShiftWarningsAdapter(quickSaleRepositoryPort);
        var warnings = warningsAdapter.findPendingWarnings(1L, 105L);

        assertThat(warnings).hasSize(1);
        assertThat(warnings.get(0)).contains("3").contains("EN_ESPERA");
    }
}
