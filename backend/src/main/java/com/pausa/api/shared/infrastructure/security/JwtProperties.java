package com.pausa.api.shared.infrastructure.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "pausa.security.jwt")
public record JwtProperties(
        String secret,
        long expirationMs
) {
}
