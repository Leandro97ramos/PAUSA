package com.pausa.api.subscriptions.domain.port.out;

import com.pausa.api.subscriptions.domain.model.SuscripcionSolicitud;
import com.pausa.api.subscriptions.domain.model.TipoSolicitudSuscripcion;

import java.util.List;
import java.util.Optional;

/**
 * Puerto de salida para persistencia y consulta de solicitudes comerciales de suscripción.
 */
public interface SubscriptionRequestRepositoryPort {

    SuscripcionSolicitud save(SuscripcionSolicitud solicitud);

    Optional<SuscripcionSolicitud> findByIdAndCompanyId(Long id, Long companyId);

    List<SuscripcionSolicitud> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    boolean existsPendingByCompanyIdAndTipo(Long companyId, TipoSolicitudSuscripcion tipo);
}
