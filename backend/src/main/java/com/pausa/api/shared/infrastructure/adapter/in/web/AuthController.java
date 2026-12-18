package com.pausa.api.shared.infrastructure.adapter.in.web;

import com.pausa.api.shared.infrastructure.persistence.UserEntity;
import com.pausa.api.shared.infrastructure.persistence.UserJpaRepository;
import com.pausa.api.shared.infrastructure.security.AuthenticatedUser;
import com.pausa.api.shared.infrastructure.security.JwtService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Endpoints base de autenticación JWT para el MVP.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final UserJpaRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthController(
            UserJpaRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public record LoginRequest(
            @NotBlank String username,
            @NotBlank String password
    ) {
    }

    public record AuthResponse(
            String token,
            Long userId,
            Long companyId,
            String username,
            String nombre,
            String role
    ) {
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        UserEntity user = userRepository.findByUsernameAndVisibleTrue(request.username().trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Credenciales inválidas"));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Credenciales inválidas");
        }

        AuthenticatedUser principal = new AuthenticatedUser(
                user.getId(),
                user.getCompanyId(),
                user.getUsername(),
                user.getRol()
        );
        String token = jwtService.generateToken(principal);

        return ResponseEntity.ok(new AuthResponse(
                token,
                user.getId(),
                user.getCompanyId(),
                user.getUsername(),
                user.getNombre(),
                user.getRol()
        ));
    }

    @GetMapping("/me")
    public ResponseEntity<AuthenticatedUser> me(@AuthenticationPrincipal AuthenticatedUser user) {
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "No autenticado");
        }
        return ResponseEntity.ok(user);
    }
}
