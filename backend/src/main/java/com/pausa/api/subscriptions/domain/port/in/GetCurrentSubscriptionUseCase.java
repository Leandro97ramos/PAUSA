package com.pausa.api.subscriptions.domain.port.in;

import com.pausa.api.subscriptions.domain.model.EstadoSuscripcion;

import java.time.Instant;
import java.util.Map;

/**
 * Caso de uso para consultar el estado efectivo y los feature flags de la suscripción del kiosco autenticado.
 */
public interface GetCurrentSubscriptionUseCase {

    CurrentSubscriptionView getCurrentSubscription();

    record CurrentSubscriptionView(
            Long companyId,
            String planCodigo,
            String planNombre,
            EstadoSuscripcion estado,
            Instant fechaInicio,
            Instant fechaVencimiento,
            long diasRestantes,
            long diasGraciaRestantes,
            boolean soloLectura,
            Map<String, Object> features
    ) {
    }
}
