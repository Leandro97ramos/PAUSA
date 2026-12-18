package com.pausa.api.contacts.infrastructure.adapter.out.persistence;

import com.pausa.api.contacts.domain.port.out.CustomerCreditPort;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Stub temporal para Sprint 3 hasta implementar el Libro Mayor de Cuentas Corrientes en Sprint 4 (Módulo 01.5).
 */
@Component
public class StubCustomerCreditAdapter implements CustomerCreditPort {

    @Override
    public void validateAndRegisterCharge(
            Long companyId,
            Long clienteId,
            Long ventaId,
            Long userId,
            BigDecimal montoFiado
    ) {
        // Sprint 4 validará clientes.estado_credito = ACTIVO, limite_credito e insertará CARGO en cuenta_corriente_movimientos
    }

    @Override
    public void registerRefundCreditNote(
            Long companyId,
            Long clienteId,
            Long ventaId,
            Long userId,
            BigDecimal montoAbono
    ) {
        // Sprint 4 insertará ABONO por devolución en cuenta_corriente_movimientos
    }
}
