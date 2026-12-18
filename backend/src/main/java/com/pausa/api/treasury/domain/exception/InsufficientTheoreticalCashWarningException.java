package com.pausa.api.treasury.domain.exception;

import com.pausa.api.shared.domain.exception.ConflictException;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Advertencia estructurada (HTTP 409) cuando un egreso supera el efectivo teórico actual
 * y confirmar_sin_saldo != true (RN-CAJ-02).
 */
public class InsufficientTheoreticalCashWarningException extends ConflictException {

    public static final String ERROR_CODE = "CAJ_INSUFFICIENT_THEORETICAL_CASH";

    public InsufficientTheoreticalCashWarningException(BigDecimal requested, BigDecimal available) {
        super(
                ERROR_CODE,
                "El egreso solicitado ($" + requested.setScale(2, RoundingMode.HALF_UP)
                        + ") supera el efectivo teórico disponible en caja ($"
                        + available.setScale(2, RoundingMode.HALF_UP)
                        + "). ¿Deseás confirmar igual?"
        );
    }
}
