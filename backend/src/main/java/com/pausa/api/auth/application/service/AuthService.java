package com.pausa.api.auth.application.service;

import com.pausa.api.auth.domain.model.UserAccount;
import com.pausa.api.auth.domain.port.in.AuthUseCase;
import com.pausa.api.auth.domain.port.out.UserRepositoryPort;
import com.pausa.api.shared.domain.exception.ResourceNotFoundException;
import com.pausa.api.shared.domain.exception.UnauthorizedException;
import com.pausa.api.shared.domain.port.out.CurrentUserPort;
import com.pausa.api.shared.infrastructure.security.AuthenticatedUser;
import com.pausa.api.shared.infrastructure.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class AuthService implements AuthUseCase {

    private final UserRepositoryPort userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final CurrentUserPort currentUserPort;

    public AuthService(
            UserRepositoryPort userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            CurrentUserPort currentUserPort
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.currentUserPort = currentUserPort;
    }

    @Override
    public AuthResult login(String username, String password) {
        String normalized = username != null ? username.trim() : "";
        UserAccount user = userRepository.findByUsername(normalized)
                .or(() -> userRepository.findByEmail(normalized))
                .filter(UserAccount::visible)
                .orElseThrow(() -> new UnauthorizedException(
                        "AUTH_INVALID_CREDENTIALS",
                        "Usuario o contraseña inválidos"
                ));

        if (!passwordEncoder.matches(password, user.passwordHash())) {
            throw new UnauthorizedException(
                    "AUTH_INVALID_CREDENTIALS",
                    "Usuario o contraseña inválidos"
            );
        }

        return issueAuthResult(user);
    }

    @Override
    public UserSummary getCurrentUser() {
        Long userId = currentUserPort.getCurrentUserId();
        Long companyId = currentUserPort.getCurrentCompanyId();

        return userRepository.findByIdAndCompanyId(userId, companyId)
                .filter(UserAccount::visible)
                .map(this::toSummary)
                .orElseGet(() -> new UserSummary(
                        userId,
                        companyId,
                        currentUserPort.getCurrentUsername(),
                        currentUserPort.getCurrentNombre(),
                        currentUserPort.getCurrentRole()
                ));
    }

    @Override
    public List<OperatorSummary> listOperators() {
        Long companyId = currentUserPort.getCurrentCompanyId();
        return userRepository.findVisibleByCompanyId(companyId).stream()
                .filter(u -> !"SUPER_ADMIN".equalsIgnoreCase(u.rol()))
                .map(u -> new OperatorSummary(
                        u.id(),
                        u.username(),
                        u.nombre(),
                        u.rol(),
                        u.hasQuickPin()
                ))
                .toList();
    }

    /**
     * RN-TUR-04: Cambio rápido de operador sin deslogueo completo y contraseña/PIN opcional.
     * Si el operador envía credencial, se valida contra su PIN rápido (si existe) o su contraseña.
     */
    @Override
    public AuthResult quickSwitch(Long targetUserId, String optionalCredential) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        UserAccount target = userRepository.findByIdAndCompanyId(targetUserId, companyId)
                .filter(UserAccount::visible)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "AUTH_OPERATOR_NOT_FOUND",
                        "Operador no encontrado o inactivo en esta sucursal"
                ));

        if (optionalCredential != null && !optionalCredential.isBlank()) {
            boolean matchesPin = target.hasQuickPin()
                    && passwordEncoder.matches(optionalCredential, target.pinRapidoHash());
            boolean matchesPassword = passwordEncoder.matches(optionalCredential, target.passwordHash());

            if (!matchesPin && !matchesPassword) {
                throw new UnauthorizedException(
                        "AUTH_INVALID_QUICK_CREDENTIAL",
                        "PIN o contraseña incorrectos para el operador seleccionado"
                );
            }
        }

        return issueAuthResult(target);
    }

    private AuthResult issueAuthResult(UserAccount user) {
        AuthenticatedUser authUser = new AuthenticatedUser(
                user.id(),
                user.companyId(),
                user.username(),
                user.nombre(),
                user.rol()
        );
        String token = jwtService.generateToken(authUser);
        return new AuthResult(token, toSummary(user));
    }

    private UserSummary toSummary(UserAccount u) {
        return new UserSummary(u.id(), u.companyId(), u.username(), u.nombre(), u.rol());
    }
}
