package com.pausa.api.subscriptions.domain.model;

import java.time.Instant;

/**
 * Registro inmutable de auditoría de cambios sobre una suscripción (tabla suscripcion_historial).
 */
public record SuscripcionHistorial(
        Long id,
        Long suscripcionId,
        Long companyId,
        String tipoEvento,
        String planAnteriorCodigo,
        String planNuevoCodigo,
        Integer diasAgregados,
        String referenciaPago,
        String motivo,
        Long actorUserId,
        Instant createdAt
) {
    public static final String EVENTO_ALTA_TRIAL = "ALTA_TRIAL";
    public static final String EVENTO_RENOVACION = "RENOVACION";
    public static final String EVENTO_CAMBIO_PLAN = "CAMBIO_PLAN";
    public static final String EVENTO_OVERRIDE_FEATURE = "OVERRIDE_FEATURE";
    public static final String EVENTO_SUSPENSION = "SUSPENSION";
    public static final String EVENTO_REACTIVACION = "REACTIVACION";
    public static final String EVENTO_GRACIA_AUTO = "GRACIA_AUTO";
}
