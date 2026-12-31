package com.pausa.api.subscriptions.domain.exception;

import com.pausa.api.shared.domain.exception.DomainException;

import java.time.Instant;

/**
 * Excepción de dominio lanzada al intentar ejecutar una operación de escritura con suscripción SUSPENDIDA (RN-SUS-03).
 */
public class SubscriptionSuspendedException extends DomainException {

    private final Instant fechaVencimiento;

    public SubscriptionSuspendedException(Instant fechaVencimiento) {
        super(
                "SUBSCRIPTION_SUSPENDED",
                "Tu suscripción se encuentra suspendida. Podés consultar tus datos en modo solo lectura hasta regularizar el pago."
        );
        this.fechaVencimiento = fechaVencimiento;
    }

    public Instant getFechaVencimiento() {
        return fechaVencimiento;
    }
}
