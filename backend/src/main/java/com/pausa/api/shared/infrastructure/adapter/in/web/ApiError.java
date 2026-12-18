package com.pausa.api.shared.infrastructure.adapter.in.web;

import java.time.Instant;
import java.util.List;

/**
 * Contrato estándar de error HTTP para toda la API de PAUSA.
 */
public record ApiError(
        Instant timestamp,
        int status,
        String code,
        String message,
        List<String> details
) {
}
