package com.pausa.api.subscriptions.infrastructure.license;

import java.time.Instant;
import java.util.Map;

/**
 * Payload JSON de una licencia local offline firmada con Ed25519 (US-SUS-05).
 */
public record OfflineLicensePayload(
        String company_name,
        String plan_codigo,
        Map<String, Object> features,
        Instant expires_at,
        Integer grace_days,
        Instant issued_at
) {
    public static final int DEFAULT_GRACE_DAYS = 7;

    public int effectiveGraceDays() {
        return grace_days != null ? grace_days : DEFAULT_GRACE_DAYS;
    }
}
