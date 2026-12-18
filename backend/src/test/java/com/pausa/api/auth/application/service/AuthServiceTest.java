package com.pausa.api.auth.application.service;

import com.pausa.api.auth.domain.model.UserAccount;
import com.pausa.api.auth.domain.port.out.UserRepositoryPort;
import com.pausa.api.auth.infrastructure.config.DevAdminPasswordInitializer;
import com.pausa.api.shared.domain.exception.UnauthorizedException;
import com.pausa.api.shared.domain.port.out.CurrentUserPort;
import com.pausa.api.shared.infrastructure.security.JwtProperties;
import com.pausa.api.shared.infrastructure.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepositoryPort userRepository;
    @Mock
    private CurrentUserPort currentUserPort;

    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        jwtService = new JwtService(
                new JwtProperties("pausa-test-secret-key-minimum-32-chars-for-hs256-2026", 60_000L)
        );
        authService = new AuthService(userRepository, passwordEncoder, jwtService, currentUserPort);
    }

    @Test
    void shouldLoginAndIssueJwtWithUserClaims() {
        String hash = passwordEncoder.encode("admin123");
        UserAccount admin = new UserAccount(1L, 1L, "Administrador", "admin", "admin@pausa.local", hash, null, "ADMIN", true);
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));

        var result = authService.login("admin", "admin123");

        assertThat(result.token()).isNotBlank();
        assertThat(result.user().id()).isEqualTo(1L);
        assertThat(result.user().companyId()).isEqualTo(1L);
        assertThat(result.user().nombre()).isEqualTo("Administrador");
        assertThat(result.user().rol()).isEqualTo("ADMIN");

        var parsed = jwtService.parseToken(result.token());
        assertThat(parsed).isPresent();
        assertThat(parsed.get().nombre()).isEqualTo("Administrador");
    }

    @Test
    void shouldRejectInvalidPasswordOnLogin() {
        String hash = passwordEncoder.encode("admin123");
        UserAccount admin = new UserAccount(1L, 1L, "Administrador", "admin", null, hash, null, "ADMIN", true);
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> authService.login("admin", "wrong-pass"))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void shouldEnforce_RN_TUR_04_quickSwitchWithOptionalCredential() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        String passHash = passwordEncoder.encode("cajeroPass");
        String pinHash = passwordEncoder.encode("4321");
        UserAccount cajero = new UserAccount(2L, 1L, "Leandro", "leandro", null, passHash, pinHash, "CAJERO", true);
        when(userRepository.findByIdAndCompanyId(2L, 1L)).thenReturn(Optional.of(cajero));

        // 1) Sin credencial (opcional según RN-TUR-04) -> éxito
        var switchNoPin = authService.quickSwitch(2L, null);
        assertThat(switchNoPin.user().username()).isEqualTo("leandro");

        // 2) Con PIN válido -> éxito
        var switchWithPin = authService.quickSwitch(2L, "4321");
        assertThat(switchWithPin.user().id()).isEqualTo(2L);

        // 3) Con PIN erróneo -> rechaza con 401
        assertThatThrownBy(() -> authService.quickSwitch(2L, "9999"))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void shouldInitializeAdminPasswordOnlyWhenPlaceholderHashIsPresent() {
        UserAccount placeholderAdmin = new UserAccount(
                1L, 1L, "Administrador", "admin", null,
                DevAdminPasswordInitializer.PLACEHOLDER_HASH, null, "ADMIN", true
        );
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(placeholderAdmin));

        var initializer = new DevAdminPasswordInitializer(userRepository, passwordEncoder, "admin123");
        initializer.run(new DefaultApplicationArguments());

        verify(userRepository, times(1)).updatePasswordHash(eq(1L), anyString());

        reset(userRepository);
        UserAccount realHashAdmin = new UserAccount(
                1L, 1L, "Administrador", "admin", null,
                passwordEncoder.encode("customPass"), null, "ADMIN", true
        );
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(realHashAdmin));
        initializer.run(new DefaultApplicationArguments());

        verify(userRepository, never()).updatePasswordHash(anyLong(), anyString());
    }
}
