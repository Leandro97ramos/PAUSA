package com.pausa.api.treasury.domain.port.out;

import java.math.BigDecimal;

/**
 * Puerto de consulta de cobros/abonos de cuenta corriente para Tesorería (RN-CAJ-01 / RN-FIA-02).
 */
public interface CreditCashFlowsPort {

    BigDecimal sumAbonosEfectivoByCajaSesion(Long cajaSesionId);

    BigDecimal sumAbonosTransferenciaByCajaSesion(Long cajaSesionId);
}
