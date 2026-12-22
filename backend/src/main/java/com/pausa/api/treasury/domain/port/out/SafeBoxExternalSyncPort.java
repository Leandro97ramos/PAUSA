package com.pausa.api.treasury.domain.port.out;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Puerto de salida para sincronizar retiros de Caja Fuerte con Google Sheets de manera idempotente (RN-CAJ-05).
 */
public interface SafeBoxExternalSyncPort {

    record WithdrawalSyncPayload(
            Long retiroId,
            Long companyId,
            Long cajaSesionId,
            Long userId,
            BigDecimal monto,
            Instant fechaRetiro,
            String observaciones
    ) {
    }

    enum SyncOutcome {
        SYNCED,
        ALREADY_PRESENT_IDEMPOTENT,
        NOT_CONFIGURED,
        AUTH_ERROR,
        TRANSIENT_ERROR
    }

    record SyncAttempt(
            SyncOutcome outcome,
            String detail
    ) {
    }

    boolean isConfigured(Long companyId);

    SyncAttempt syncWithdrawal(WithdrawalSyncPayload payload);
}
