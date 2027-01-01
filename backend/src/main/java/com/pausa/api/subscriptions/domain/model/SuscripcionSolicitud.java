package com.pausa.api.subscriptions.domain.model;

import java.time.Instant;

/**
 * Entidad pura de dominio que representa una solicitud comercial de suscripción
 * (tabla suscripcion_solicitudes).
 */
public record SuscripcionSolicitud(
        Long id,
        Long companyId,
        Long suscripcionId,
        TipoSolicitudSuscripcion tipo,
        EstadoSolicitudSuscripcion estado,
        String planSolicitadoCodigo,
        Integer diasSolicitados,
        String referenciaPago,
        String motivo,
        String respuestaAdmin,
        Long solicitadoPorUserId,
        Long resueltoPorUserId,
        Instant resueltoAt,
        Instant createdAt,
        Instant updatedAt
) {
}
