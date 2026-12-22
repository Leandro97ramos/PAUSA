package com.pausa.api.treasury.domain.model;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Entidad pura de dominio para retiros a Caja Fuerte y su estado de sincronización (Módulo 01.9 — RN-CAJ-05).
 */
public record SafeBoxWithdrawal(
        Long id,
        Long cajaSesionId,
        Long userId,
        BigDecimal monto,
        Instant fechaRetiro,
        String observaciones,
        SyncStatus syncStatus,
        int syncIntentos,
        Instant fechaSincronizacion
) {
    public enum SyncStatus {
        PENDIENTE_SYNC,
        SINCRONIZADO,
        ERROR
    }
}
