package com.pausa.api.subscriptions.domain.port.out;

import com.pausa.api.subscriptions.domain.model.Suscripcion;

import java.util.List;
import java.util.Optional;

/**
 * Puerto de consulta agregada para listar kioscos con su suscripción, datos de contacto y empleados activos.
 */
public interface KioskSubscriptionQueryPort {

    List<KioskSubscriptionRecord> findAllKiosksWithSubscriptions();

    Optional<KioskSubscriptionRecord> findKioskWithSubscription(Long companyId);

    record KioskSubscriptionRecord(
            Long companyId,
            String companyNombre,
            String cuit,
            String direccion,
            String telefono,
            String adminEmail,
            String adminUsername,
            long empleadosActivos,
            Suscripcion suscripcion
    ) {
    }
}
