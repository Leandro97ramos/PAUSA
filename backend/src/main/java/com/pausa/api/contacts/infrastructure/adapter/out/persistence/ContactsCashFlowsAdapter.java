package com.pausa.api.contacts.infrastructure.adapter.out.persistence;

import com.pausa.api.treasury.domain.port.out.CreditCashFlowsPort;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Adaptador que informa a Tesorería (01.2) los abonos cobrados de cuentas corrientes en la sesión de caja activa
 * discriminados por medio de pago (RN-FIA-02 / RN-CAJ-01).
 */
@Component
public class ContactsCashFlowsAdapter implements CreditCashFlowsPort {

    private final AccountMovementJpaRepository movementRepository;

    public ContactsCashFlowsAdapter(AccountMovementJpaRepository movementRepository) {
        this.movementRepository = movementRepository;
    }

    @Override
    public BigDecimal sumAbonosEfectivoByCajaSesion(Long cajaSesionId) {
        BigDecimal v = movementRepository.sumAbonosByCajaSesionAndMethodCode(cajaSesionId, "EFECTIVO");
        return v != null ? v : BigDecimal.ZERO;
    }

    @Override
    public BigDecimal sumAbonosTransferenciaByCajaSesion(Long cajaSesionId) {
        BigDecimal v = movementRepository.sumAbonosByCajaSesionAndMethodCode(cajaSesionId, "TRANSFERENCIA");
        return v != null ? v : BigDecimal.ZERO;
    }
}
