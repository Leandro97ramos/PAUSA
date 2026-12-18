package com.pausa.api.config.domain.model;

import java.time.Instant;
import java.util.Map;

/**
 * Detalle de configuración (Nivel 3 del motor de catálogos).
 */
public record ConfigDetail(
        Long id,
        Long configHeaderId,
        String headerCode,
        Long companyId,
        String name,
        String code,
        String description,
        Long parentId,
        boolean systemParameter,
        Map<String, Object> attribute,
        boolean visible,
        Instant createdAt
) {
    public ConfigDetail withVisible(boolean newVisible) {
        return new ConfigDetail(
                id, configHeaderId, headerCode, companyId, name, code,
                description, parentId, systemParameter, attribute, newVisible, createdAt
        );
    }
}
