package com.pausa.api.subscriptions.domain.model;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Entidad pura de dominio que representa la suscripción 1:1 de una sucursal (tabla suscripciones).
 */
public record Suscripcion(
        Long id,
        Long companyId,
        Long planId,
        Plan plan,
        EstadoSuscripcion estado,
        Instant fechaInicio,
        Instant fechaVencimiento,
        int diasGracia,
        Map<String, Object> overridesFeatures,
        Instant updatedAt
) {
    public Suscripcion {
        if (diasGracia < 0) {
            throw new IllegalArgumentException("diasGracia no puede ser negativo");
        }
        if (planId == null && plan != null) {
            planId = plan.id();
        }
        overridesFeatures = overridesFeatures == null
                ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(overridesFeatures));
    }
}
