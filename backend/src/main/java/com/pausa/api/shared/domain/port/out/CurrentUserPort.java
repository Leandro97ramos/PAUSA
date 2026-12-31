package com.pausa.api.shared.domain.port.out;

/**
 * Puerto para resolver el usuario y sucursal activos desde el contexto de seguridad (RN-GEN-03).
 */
public interface CurrentUserPort {

    Long getCurrentUserId();

    Long getCurrentCompanyId();

    String getCurrentUsername();

    String getCurrentNombre();

    String getCurrentRole();

    default boolean isAdmin() {
        return "ADMIN".equalsIgnoreCase(getCurrentRole());
    }

    default boolean isSuperAdmin() {
        return "SUPER_ADMIN".equalsIgnoreCase(getCurrentRole());
    }
}
