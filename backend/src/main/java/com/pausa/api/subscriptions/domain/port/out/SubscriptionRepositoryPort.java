package com.pausa.api.subscriptions.domain.port.out;

import com.pausa.api.subscriptions.domain.model.Suscripcion;
import com.pausa.api.subscriptions.domain.model.SuscripcionHistorial;

import java.util.List;
import java.util.Optional;

/**
 * Puerto de salida para acceso y persistencia de suscripciones e historial auditable.
 */
public interface SubscriptionRepositoryPort {

    Optional<Suscripcion> findByCompanyId(Long companyId);

    Optional<Suscripcion> findSubscriptionById(Long id);

    List<Suscripcion> findAllSubscriptions();

    Suscripcion save(Suscripcion suscripcion);

    SuscripcionHistorial saveHistorial(SuscripcionHistorial historial);

    List<SuscripcionHistorial> findHistorialByCompanyId(Long companyId);
}
