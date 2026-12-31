package com.pausa.api.subscriptions.domain.exception;

import com.pausa.api.shared.domain.exception.DomainException;

/**
 * Excepción de dominio lanzada cuando se alcanza un límite cuantitativo del plan (ej. max_empleados, RN-SUS-05).
 */
public class PlanLimitReachedException extends DomainException {

    private final String limitKey;
    private final long currentValue;
    private final int maxValue;

    public PlanLimitReachedException(String limitKey, long currentValue, int maxValue, String message) {
        super("PLAN_LIMIT_REACHED", message);
        this.limitKey = limitKey;
        this.currentValue = currentValue;
        this.maxValue = maxValue;
    }

    public String getLimitKey() {
        return limitKey;
    }

    public long getCurrentValue() {
        return currentValue;
    }

    public int getMaxValue() {
        return maxValue;
    }
}
