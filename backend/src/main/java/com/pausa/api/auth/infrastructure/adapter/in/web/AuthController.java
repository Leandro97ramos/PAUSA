package com.pausa.api.auth.infrastructure.adapter.in.web;

import com.pausa.api.auth.domain.port.in.AuthUseCase;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthUseCase authUseCase;

    public AuthController(AuthUseCase authUseCase) {
        this.authUseCase = authUseCase;
    }

    public record LoginRequest(
            @NotBlank String username,
            @NotBlank String password
    ) {
    }

    public record QuickSwitchRequest(
            @NotNull Long target_user_id,
            String credential
    ) {
    }

    public record UserResponse(
            Long id,
            Long company_id,
            String username,
            String nombre,
            String rol
    ) {
        static UserResponse from(AuthUseCase.UserSummary u) {
            return new UserResponse(u.id(), u.companyId(), u.username(), u.nombre(), u.rol());
        }
    }

    public record AuthTokenResponse(
            String token,
            UserResponse user
    ) {
        static AuthTokenResponse from(AuthUseCase.AuthResult result) {
            return new AuthTokenResponse(result.token(), UserResponse.from(result.user()));
        }
    }

    public record OperatorResponse(
            Long id,
            String username,
            String nombre,
            String rol,
            boolean tiene_pin_configurado
    ) {
        static OperatorResponse from(AuthUseCase.OperatorSummary op) {
            return new OperatorResponse(
                    op.id(),
                    op.username(),
                    op.nombre(),
                    op.rol(),
                    op.tienePinConfigurado()
            );
        }
    }

    @PostMapping("/login")
    public ResponseEntity<AuthTokenResponse> login(@Valid @RequestBody LoginRequest request) {
        var result = authUseCase.login(request.username(), request.password());
        return ResponseEntity.ok(AuthTokenResponse.from(result));
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponse> me() {
        return ResponseEntity.ok(UserResponse.from(authUseCase.getCurrentUser()));
    }

    @GetMapping("/operadores")
    public ResponseEntity<List<OperatorResponse>> listOperators() {
        List<OperatorResponse> operators = authUseCase.listOperators().stream()
                .map(OperatorResponse::from)
                .toList();
        return ResponseEntity.ok(operators);
    }

    @PostMapping("/cambio-rapido")
    public ResponseEntity<AuthTokenResponse> quickSwitch(@Valid @RequestBody QuickSwitchRequest request) {
        var result = authUseCase.quickSwitch(request.target_user_id(), request.credential());
        return ResponseEntity.ok(AuthTokenResponse.from(result));
    }
}
