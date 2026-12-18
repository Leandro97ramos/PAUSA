package com.pausa.api.shared.infrastructure.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private final JwtService jwtService = new JwtService(
            new JwtProperties("pausa-test-secret-key-minimum-32-chars-for-hs256-2026", 60_000L)
    );

    @Test
    void shouldGenerateAndParseTokenWithLongIdsAndNombre() {
        var user = new AuthenticatedUser(1L, 1L, "admin", "Administrador", "ADMIN");

        String token = jwtService.generateToken(user);
        var parsed = jwtService.parseToken(token);

        assertThat(parsed).isPresent();
        assertThat(parsed.get().userId()).isEqualTo(1L);
        assertThat(parsed.get().companyId()).isEqualTo(1L);
        assertThat(parsed.get().username()).isEqualTo("admin");
        assertThat(parsed.get().nombre()).isEqualTo("Administrador");
        assertThat(parsed.get().role()).isEqualTo("ADMIN");
    }

    @Test
    void shouldRejectInvalidToken() {
        assertThat(jwtService.parseToken("invalid.jwt.token")).isEmpty();
    }
}
