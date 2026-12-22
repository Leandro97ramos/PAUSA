package com.pausa.api.contacts.domain.model;

import java.time.Instant;

public record Supplier(
        Long id,
        Long companyId,
        String nombre,
        String telefono,
        String cuit,
        String email,
        String notas,
        boolean visible,
        Instant createdAt
) {
}
