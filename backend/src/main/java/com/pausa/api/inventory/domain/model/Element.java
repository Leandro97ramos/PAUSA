package com.pausa.api.inventory.domain.model;

import java.time.Instant;

/**
 * Identidad física global de un artículo (tabla elementos).
 */
public record Element(
        Long id,
        String codigoBarras,
        String nombre,
        String descripcion,
        Long marcaConfigId,
        Long categoriaConfigId,
        Long unidadConfigId,
        String imagenUrl,
        Instant createdAt
) {
}
