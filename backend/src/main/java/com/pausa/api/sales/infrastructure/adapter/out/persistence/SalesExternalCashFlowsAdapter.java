package com.pausa.api.sales.infrastructure.adapter.out.persistence;

import com.pausa.api.treasury.domain.port.out.ExternalCashFlowsPort;
import com.pausa.api.treasury.domain.port.out.SalesCashFlowsPort;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Adaptador real que informa a Tesorería (01.2) y al panel derecho del POS:
 * - Ventas en efectivo y por transferencia del turno
 * - Ganancia bruta neta O(1) usando costo_unitario_historico (RN-POS-02 / RN-REP-01)
 * - Devoluciones en efectivo (solo cuando metodo_reintegro_config_id es EFECTIVO, RN-POS-06 / RN-CAJ-01)
 */
@Component
public class SalesExternalCashFlowsAdapter implements SalesCashFlowsPort, ExternalCashFlowsPort {

    private final SaleJpaRepository saleRepository;
    private final SaleReturnJpaRepository saleReturnRepository;

    public SalesExternalCashFlowsAdapter(
            SaleJpaRepository saleRepository,
            SaleReturnJpaRepository saleReturnRepository
    ) {
        this.saleRepository = saleRepository;
        this.saleReturnRepository = saleReturnRepository;
    }

    @Override
    public BigDecimal sumVentasEfectivoByTurno(Long turnoId) {
        BigDecimal v = saleRepository.sumPaymentsByTurnoAndMethodCode(turnoId, "EFECTIVO");
        return v != null ? v : BigDecimal.ZERO;
    }

    @Override
    public BigDecimal sumVentasTransferenciaByTurno(Long turnoId) {
        BigDecimal v = saleRepository.sumPaymentsByTurnoAndMethodCode(turnoId, "TRANSFERENCIA");
        return v != null ? v : BigDecimal.ZERO;
    }

    @Override
    public BigDecimal sumGananciaEstimadaByTurno(Long turnoId) {
        BigDecimal v = saleRepository.calculateShiftGrossProfit(turnoId);
        return v != null ? v : BigDecimal.ZERO;
    }

    @Override
    public BigDecimal sumAbonosFiadosEfectivoByCajaSesion(Long cajaSesionId) {
        // Sprint 4 (Módulo 01.5 Cuenta Corriente)
        return BigDecimal.ZERO;
    }

    @Override
    public BigDecimal sumRetirosCajaFuerteByCajaSesion(Long cajaSesionId) {
        // Sprint 4 (Módulo 01.9 Caja Fuerte)
        return BigDecimal.ZERO;
    }

    @Override
    public BigDecimal sumDevolucionesEfectivoByTurno(Long turnoId) {
        BigDecimal v = saleReturnRepository.sumCashRefundsByTurno(turnoId);
        return v != null ? v : BigDecimal.ZERO;
    }
}
