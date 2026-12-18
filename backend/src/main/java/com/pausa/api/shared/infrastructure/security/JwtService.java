package com.pausa.api.shared.infrastructure.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Optional;

/**
 * Servicio para emisión y validación de tokens JWT con userId, companyId, rol y nombre.
 */
@Service
public class JwtService {

    private static final String CLAIM_USER_ID = "user_id";
    private static final String CLAIM_COMPANY_ID = "company_id";
    private static final String CLAIM_ROLE = "role";
    private static final String CLAIM_NOMBRE = "nombre";

    private final JwtProperties properties;
    private final SecretKey signingKey;

    public JwtService(JwtProperties properties) {
        this.properties = properties;
        this.signingKey = Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8));
    }

    public String generateToken(AuthenticatedUser user) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + properties.expirationMs());

        return Jwts.builder()
                .subject(user.username())
                .claim(CLAIM_USER_ID, user.userId())
                .claim(CLAIM_COMPANY_ID, user.companyId() != null ? user.companyId() : 1L)
                .claim(CLAIM_ROLE, user.role())
                .claim(CLAIM_NOMBRE, user.nombre() != null ? user.nombre() : user.username())
                .issuedAt(now)
                .expiration(expiry)
                .signWith(signingKey)
                .compact();
    }

    public Optional<AuthenticatedUser> parseToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            Long userId = claims.get(CLAIM_USER_ID, Long.class);
            Long companyId = claims.get(CLAIM_COMPANY_ID, Long.class);
            String role = claims.get(CLAIM_ROLE, String.class);
            String nombre = claims.get(CLAIM_NOMBRE, String.class);
            String username = claims.getSubject();

            if (userId == null || companyId == null || username == null || role == null) {
                return Optional.empty();
            }
            return Optional.of(new AuthenticatedUser(
                    userId,
                    companyId,
                    username,
                    nombre != null ? nombre : username,
                    role
            ));
        } catch (Exception ex) {
            return Optional.empty();
        }
    }
}
