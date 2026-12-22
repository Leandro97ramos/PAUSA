package com.pausa.api.inventory.domain.exception;

import com.pausa.api.shared.domain.exception.DomainException;

public class InventoryValidationException extends DomainException {

    public InventoryValidationException(String code, String message) {
        super(code, message);
    }
}
