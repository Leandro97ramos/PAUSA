package com.pausa.api.shared.domain.exception;

/**
 * Excepción base de dominio para reglas de negocio de PAUSA.
 */
public abstract class DomainException extends RuntimeException {

    private final String code;

    protected DomainException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
