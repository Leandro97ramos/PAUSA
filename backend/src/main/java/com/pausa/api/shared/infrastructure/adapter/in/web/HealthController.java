package com.pausa.api.shared.infrastructure.adapter.in.web;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

/**
 * Endpoint público de verificación de arranque y conectividad para el frontend.
 */
@RestController
@RequestMapping("/api/v1/health")
public class HealthController {

    public record HealthResponse(
            String status,
            String service,
            String version,
            Instant timestamp
    ) {
    }

    @GetMapping
    public ResponseEntity<HealthResponse> health() {
        return ResponseEntity.ok(new HealthResponse(
                "UP",
                "pausa-api",
                "0.1.0-SNAPSHOT",
                Instant.now()
        ));
    }
}
