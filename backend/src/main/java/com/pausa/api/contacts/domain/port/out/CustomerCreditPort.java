package com.pausa.api.contacts.domain.port.out;

import java.math.BigDecimal;

/**
 * Puerto para validación de crédito y movimientos en cuenta corriente / fiados (RN-POS-04 y RN-POS-06).
 */
public interface CustomerCreditPort {

    void validateCustomerBelongsToCompany(Long companyId, Long clienteId);

    void validateAndRegisterCharge(
            Long companyId,
            Long clienteId,
            Long ventaId,
            Long userId,
            BigDecimal montoFiado
    );

    void registerRefundCreditNote(
            Long companyId,
            Long clienteId,
            Long ventaId,
            Long userId,
            BigDecimal montoAbono
    );
}
