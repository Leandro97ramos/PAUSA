package com.pausa.api.subscriptions.domain.port.in;

import com.pausa.api.subscriptions.domain.model.SuscripcionSolicitud;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Casos de uso de autogestión comercial de planes y solicitudes para el kiosco autenticado.
 */
public interface ManageSubscriptionRequestsUseCase {

    List<ContractablePlanView> listContractablePlans();

    List<SuscripcionSolicitud> listCurrentCompanyRequests();

    SuscripcionSolicitud createRequest(CreateSubscriptionRequestCommand command);

    SuscripcionSolicitud cancelRequest(Long requestId);

    record ContractablePlanView(
            String codigo,
            String nombre,
            String descripcion,
            BigDecimal precioMensual,
            Map<String, Object> features
    ) {
    }

    record CreateSubscriptionRequestCommand(
            String tipo,
            String planSolicitadoCodigo,
            Integer diasSolicitados,
            String referenciaPago,
            String motivo
    ) {
    }
}
