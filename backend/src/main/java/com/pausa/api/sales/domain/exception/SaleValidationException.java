package com.pausa.api.sales.domain.exception;

import com.pausa.api.shared.domain.exception.DomainException;

public class SaleValidationException extends DomainException {

    public SaleValidationException(String code, String message) {
        super(code, message);
    }
}
