package com.pausa.api.subscriptions.domain.port.out;

import com.pausa.api.subscriptions.domain.model.Suscripcion;

import java.util.Optional;

/**
 * Estrategia para resolver la suscripción vigente de una sucursal según el modo de despliegue:
 * SAAS (PostgreSQL) o LOCAL (licencia firmada Ed25519 offline).
 */
public interface SubscriptionSourcePort {

    Optional<Suscripcion> resolveForCompany(Long companyId);
}
