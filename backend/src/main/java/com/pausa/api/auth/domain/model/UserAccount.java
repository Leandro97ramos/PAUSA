package com.pausa.api.auth.domain.model;

/**
 * Entidad pura de dominio para usuarios del sistema (tabla usuarios).
 */
public record UserAccount(
        Long id,
        Long companyId,
        String nombre,
        String username,
        String email,
        String passwordHash,
        String pinRapidoHash,
        String rol,
        boolean visible
) {
    public boolean hasQuickPin() {
        return pinRapidoHash != null && !pinRapidoHash.isBlank();
    }
}
