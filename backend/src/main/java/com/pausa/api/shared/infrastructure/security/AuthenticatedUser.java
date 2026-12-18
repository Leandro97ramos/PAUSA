package com.pausa.api.shared.infrastructure.security;

/**
 * Identidad autenticada extraída del JWT (RN-GEN-01: IDs en Long, RN-GEN-03: companyId en JWT).
 */
public record AuthenticatedUser(
        Long userId,
        Long companyId,
        String username,
        String nombre,
        String role
) {
    public AuthenticatedUser(Long userId, Long companyId, String username, String role) {
        this(userId, companyId, username, username, role);
    }
}
