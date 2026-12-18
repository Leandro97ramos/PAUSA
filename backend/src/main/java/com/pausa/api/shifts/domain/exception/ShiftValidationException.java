package com.pausa.api.shifts.domain.exception;

import com.pausa.api.shared.domain.exception.DomainException;

public class ShiftValidationException extends DomainException {

    public ShiftValidationException(String code, String message) {
        super(code, message);
    }
}
