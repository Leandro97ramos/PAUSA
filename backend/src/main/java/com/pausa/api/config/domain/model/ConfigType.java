package com.pausa.api.config.domain.model;

import java.time.Instant;

/**
 * Tipo de configuración (Nivel 1 del motor de catálogos).
 */
public record ConfigType(
        Long id,
        String name,
        boolean catalogue,
        Instant createdAt
) {
}
