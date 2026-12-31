package com.pausa.api.subscriptions.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Entidad pura de dominio que representa un plan comercial (tabla planes).
 */
public record Plan(
        Long id,
        String codigo,
        String nombre,
        String descripcion,
        BigDecimal precioMensual,
        Map<String, Object> features,
        boolean activo,
        Instant createdAt,
        Instant updatedAt
) {
    public Plan {
        features = features == null
                ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(features));
        precioMensual = precioMensual == null ? BigDecimal.ZERO : precioMensual;
    }
}
