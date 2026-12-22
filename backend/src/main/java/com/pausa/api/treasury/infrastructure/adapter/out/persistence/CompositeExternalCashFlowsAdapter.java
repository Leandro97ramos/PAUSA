package com.pausa.api.treasury.infrastructure.adapter.out.persistence;

import com.pausa.api.treasury.domain.port.out.CreditCashFlowsPort;
import com.pausa.api.treasury.domain.port.out.ExternalCashFlowsPort;
import com.pausa.api.treasury.domain.port.out.SalesCashFlowsPort;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Adaptador primario que unifica en Tesorería los flujos de efectivo de:
 * - Ventas y devoluciones del POS (01.1 vía SalesCashFlowsPort)
 * - Abonos de cuenta corriente / fiados (01.5 vía CreditCashFlowsPort)
 * - Retiros a Caja Fuerte (01.9 vía SafeBoxWithdrawalJpaRepository)
 * cumpliendo la fórmula completa de RN-CAJ-01 sin acoplar repositorios entre módulos.
 */
@Primary
@Component
public class CompositeExternalCashFlowsAdapter implements ExternalCashFlowsPort {

    private final SalesCashFlowsPort salesCashFlowsPort;
    private final CreditCashFlowsPort creditCashFlowsPort;
    private final SafeBoxWithdrawalJpaRepository safeBoxWithdrawalRepository;

    public CompositeExternalCashFlowsAdapter(
            SalesCashFlowsPort salesCashFlowsPort,
            CreditCashFlowsPort creditCashFlowsPort,
            SafeBoxWithdrawalJpaRepository safeBoxWithdrawalRepository
    ) {
        this.salesCashFlowsPort = salesCashFlowsPort;
        this.creditCashFlowsPort = creditCashFlowsPort;
        this.safeBoxWithdrawalRepository = safeBoxWithdrawalRepository;
    }

    @Override
    public BigDecimal sumVentasEfectivoByTurno(Long turnoId) {
        return salesCashFlowsPort.sumVentasEfectivoByTurno(turnoId);
    }

    @Override
    public BigDecimal sumVentasTransferenciaByTurno(Long turnoId) {
        return salesCashFlowsPort.sumVentasTransferenciaByTurno(turnoId);
    }

    @Override
    public BigDecimal sumGananciaEstimadaByTurno(Long turnoId) {
        return salesCashFlowsPort.sumGananciaEstimadaByTurno(turnoId);
    }

    @Override
    public BigDecimal sumAbonosFiadosEfectivoByCajaSesion(Long cajaSesionId) {
        return creditCashFlowsPort.sumAbonosEfectivoByCajaSesion(cajaSesionId);
    }

    @Override
    public BigDecimal sumAbonosFiadosTransferenciaByCajaSesion(Long cajaSesionId) {
        return creditCashFlowsPort.sumAbonosTransferenciaByCajaSesion(cajaSesionId);
    }

    @Override
    public BigDecimal sumRetirosCajaFuerteByCajaSesion(Long cajaSesionId) {
        BigDecimal v = safeBoxWithdrawalRepository.sumMontoByCajaSesionId(cajaSesionId);
        return v != null ? v : BigDecimal.ZERO;
    }

    @Override
    public BigDecimal sumDevolucionesEfectivoByTurno(Long turnoId) {
        return salesCashFlowsPort.sumDevolucionesEfectivoByTurno(turnoId);
    }
}
