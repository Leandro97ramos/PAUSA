package com.pausa.api.subscriptions.infrastructure.adapter.in.web;

import com.pausa.api.subscriptions.domain.port.in.GetCurrentSubscriptionUseCase;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

/**
 * Controlador REST para consultar el estado y permisos de la suscripción del kiosco autenticado (US-SUS-02).
 * Deriva company_id exclusivamente del JWT; no acepta query params de sucursal.
 */
@RestController
@RequestMapping("/api/v1/suscripcion")
public class SubscriptionController {

    private final GetCurrentSubscriptionUseCase getCurrentSubscriptionUseCase;

    public SubscriptionController(GetCurrentSubscriptionUseCase getCurrentSubscriptionUseCase) {
        this.getCurrentSubscriptionUseCase = getCurrentSubscriptionUseCase;
    }

    public record PlanSummaryResponse(
            String codigo,
            String nombre
    ) {
    }

    public record CurrentSubscriptionResponse(
            Long company_id,
            PlanSummaryResponse plan,
            String estado,
            Instant fecha_inicio,
            Instant fecha_vencimiento,
            long dias_restantes,
            long dias_gracia_restantes,
            boolean solo_lectura,
            Map<String, Object> features
    ) {
        static CurrentSubscriptionResponse from(GetCurrentSubscriptionUseCase.CurrentSubscriptionView v) {
            return new CurrentSubscriptionResponse(
                    v.companyId(),
                    new PlanSummaryResponse(v.planCodigo(), v.planNombre()),
                    v.estado().name(),
                    v.fechaInicio(),
                    v.fechaVencimiento(),
                    v.diasRestantes(),
                    v.diasGraciaRestantes(),
                    v.soloLectura(),
                    v.features()
            );
        }
    }

    @GetMapping("/actual")
    public ResponseEntity<CurrentSubscriptionResponse> getCurrentSubscription() {
        return ResponseEntity.ok(CurrentSubscriptionResponse.from(
                getCurrentSubscriptionUseCase.getCurrentSubscription()
        ));
    }
}
