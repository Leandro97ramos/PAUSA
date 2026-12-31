package com.pausa.api.subscriptions.domain.port.out;

/**
 * Puerto de salida expuesto a otros módulos para validar límites cuantitativos del plan (RN-SUS-05).
 */
public interface SubscriptionLimitPort {

    void validateMaxEmployeesLimit(Long companyId, long currentActiveEmployees);
}
