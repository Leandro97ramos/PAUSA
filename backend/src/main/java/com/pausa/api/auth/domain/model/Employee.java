package com.pausa.api.auth.domain.model;

/**
 * Entidad pura de dominio para empleados / operadores de mostrador (tabla empleados).
 * Separada de usuarios (login JWT del kiosco).
 */
public record Employee(
        Long id,
        Long companyId,
        String nombre,
        String rolOperativo,
        String pinRapidoHash,
        boolean visible
) {
    public boolean hasQuickPin() {
        return pinRapidoHash != null && !pinRapidoHash.isBlank();
    }
}
