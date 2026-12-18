package com.pausa.api.config.domain.model;

import java.time.Instant;

/**
 * Cabecera de configuración (Nivel 2 del motor de catálogos).
 */
public record ConfigHeader(
        Long id,
        Long configTypeId,
        String name,
        String code,
        boolean visible,
        Instant createdAt
) {
}
