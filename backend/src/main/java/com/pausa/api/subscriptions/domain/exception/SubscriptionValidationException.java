package com.pausa.api.subscriptions.domain.exception;

import com.pausa.api.shared.domain.exception.DomainException;

/**
 * Excepción de validación para operaciones comerciales de suscripciones (HTTP 400).
 */
public class SubscriptionValidationException extends DomainException {

    public SubscriptionValidationException(String code, String message) {
        super(code, message);
    }
}
