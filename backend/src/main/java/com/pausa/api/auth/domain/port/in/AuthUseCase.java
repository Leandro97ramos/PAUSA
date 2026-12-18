package com.pausa.api.auth.domain.port.in;

import java.util.List;

public interface AuthUseCase {

    record UserSummary(
            Long id,
            Long companyId,
            String username,
            String nombre,
            String rol
    ) {
    }

    record OperatorSummary(
            Long id,
            String username,
            String nombre,
            String rol,
            boolean tienePinConfigurado
    ) {
    }

    record AuthResult(
            String token,
            UserSummary user
    ) {
    }

    AuthResult login(String username, String password);

    UserSummary getCurrentUser();

    List<OperatorSummary> listOperators();

    AuthResult quickSwitch(Long targetUserId, String optionalCredential);
}
