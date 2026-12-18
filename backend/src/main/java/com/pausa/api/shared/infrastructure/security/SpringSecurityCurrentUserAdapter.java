package com.pausa.api.shared.infrastructure.security;

import com.pausa.api.shared.domain.port.out.CurrentUserPort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Resuelve estrictamente la identidad desde el JWT autenticado en SecurityContextHolder (RN-GEN-03).
 */
@Component
public class SpringSecurityCurrentUserAdapter implements CurrentUserPort {

    private AuthenticatedUser resolve() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user) {
            return user;
        }
        throw new AccessDeniedException("Sesión no autenticada: se requiere un token JWT válido");
    }

    @Override
    public Long getCurrentUserId() {
        return resolve().userId();
    }

    @Override
    public Long getCurrentCompanyId() {
        return resolve().companyId();
    }

    @Override
    public String getCurrentUsername() {
        return resolve().username();
    }

    @Override
    public String getCurrentNombre() {
        return resolve().nombre();
    }

    @Override
    public String getCurrentRole() {
        return resolve().role();
    }
}
