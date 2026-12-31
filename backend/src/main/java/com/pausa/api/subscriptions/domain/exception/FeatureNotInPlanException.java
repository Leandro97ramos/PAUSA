package com.pausa.api.subscriptions.domain.exception;

import com.pausa.api.shared.domain.exception.DomainException;

/**
 * Excepción de dominio lanzada cuando la sucursal intenta usar un módulo no habilitado en su plan ni overrides.
 */
public class FeatureNotInPlanException extends DomainException {

    private final String feature;
    private final String planActual;
    private final String planRequerido;

    public FeatureNotInPlanException(String feature, String planActual, String planRequerido, String message) {
        super("FEATURE_NOT_IN_PLAN", message);
        this.feature = feature;
        this.planActual = planActual;
        this.planRequerido = planRequerido;
    }

    public String getFeature() {
        return feature;
    }

    public String getPlanActual() {
        return planActual;
    }

    public String getPlanRequerido() {
        return planRequerido;
    }
}
