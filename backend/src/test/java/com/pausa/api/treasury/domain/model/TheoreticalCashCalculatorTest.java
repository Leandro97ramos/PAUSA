package com.pausa.api.treasury.domain.model;

import com.pausa.api.treasury.domain.port.out.CreditCashFlowsPort;
import com.pausa.api.treasury.domain.port.out.SalesCashFlowsPort;
import com.pausa.api.treasury.infrastructure.adapter.out.persistence.CompositeExternalCashFlowsAdapter;
import com.pausa.api.treasury.infrastructure.adapter.out.persistence.SafeBoxWithdrawalJpaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TheoreticalCashCalculatorTest {

    @Mock
    private SalesCashFlowsPort salesCashFlowsPort;
    @Mock
    private CreditCashFlowsPort creditCashFlowsPort;
    @Mock
    private SafeBoxWithdrawalJpaRepository safeBoxWithdrawalRepository;

    @Test
    void shouldEnforce_RN_CAJ_01_subtractSafeBoxWithdrawalsAndAddCashCreditPayments() {
        var adapter = new CompositeExternalCashFlowsAdapter(
                salesCashFlowsPort,
                creditCashFlowsPort,
                safeBoxWithdrawalRepository
        );

        when(salesCashFlowsPort.sumVentasEfectivoByTurno(105L)).thenReturn(new BigDecimal("40000.0000"));
        when(creditCashFlowsPort.sumAbonosEfectivoByCajaSesion(205L)).thenReturn(new BigDecimal("5000.0000"));
        when(safeBoxWithdrawalRepository.sumMontoByCajaSesionId(205L)).thenReturn(new BigDecimal("30000.0000"));
        when(salesCashFlowsPort.sumDevolucionesEfectivoByTurno(105L)).thenReturn(new BigDecimal("1500.0000"));

        // Saldo inicial: 15.000
        // + Ventas efectivo: 40.000
        // + Abonos CC efectivo: 5.000
        // + Ingresos manuales: 2.000
        // - Egresos manuales: 3.500
        // - Retiros Caja Fuerte: 30.000
        // - Devoluciones efectivo: 1.500
        // = 27.000,00
        var components = new TheoreticalCashCalculator.CashComponents(
                new BigDecimal("15000.0000"),
                adapter.sumVentasEfectivoByTurno(105L),
                adapter.sumAbonosFiadosEfectivoByCajaSesion(205L),
                new BigDecimal("2000.0000"),
                new BigDecimal("3500.0000"),
                adapter.sumRetirosCajaFuerteByCajaSesion(205L),
                adapter.sumDevolucionesEfectivoByTurno(105L)
        );

        assertThat(components.totalIngresos()).isEqualByComparingTo("47000.00");
        assertThat(components.totalEgresos()).isEqualByComparingTo("35000.00");
        assertThat(components.efectivoTeorico()).isEqualByComparingTo("27000.00");
    }
}
