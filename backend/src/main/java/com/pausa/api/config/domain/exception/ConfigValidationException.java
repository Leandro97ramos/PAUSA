package com.pausa.api.config.domain.exception;

import com.pausa.api.shared.domain.exception.DomainException;

public class ConfigValidationException extends DomainException {

    public ConfigValidationException(String code, String message) {
        super(code, message);
    }
}
