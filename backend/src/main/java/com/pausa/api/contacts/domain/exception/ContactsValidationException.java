package com.pausa.api.contacts.domain.exception;

import com.pausa.api.shared.domain.exception.DomainException;

public class ContactsValidationException extends DomainException {

    public ContactsValidationException(String code, String message) {
        super(code, message);
    }
}
