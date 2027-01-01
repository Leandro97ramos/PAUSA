package com.pausa.api.subscriptions.infrastructure.adapter.out.persistence;

import com.pausa.api.subscriptions.domain.model.Suscripcion;
import com.pausa.api.subscriptions.domain.port.out.SubscriptionRepositoryPort;
import com.pausa.api.subscriptions.domain.port.out.SubscriptionSourcePort;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Fuente de suscripciones por defecto para modo SAAS: lee directamente desde PostgreSQL.
 */
@Component
@ConditionalOnProperty(name = "pausa.deployment.mode", havingValue = "SAAS", matchIfMissing = true)
public class DatabaseSubscriptionSourceAdapter implements SubscriptionSourcePort {

    private final SubscriptionRepositoryPort subscriptionRepositoryPort;

    public DatabaseSubscriptionSourceAdapter(SubscriptionRepositoryPort subscriptionRepositoryPort) {
        this.subscriptionRepositoryPort = subscriptionRepositoryPort;
    }

    @Override
    public Optional<Suscripcion> resolveForCompany(Long companyId) {
        return subscriptionRepositoryPort.findByCompanyId(companyId);
    }
}
