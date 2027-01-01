package com.pausa.api.subscriptions.infrastructure.adapter.in.web;

import com.pausa.api.subscriptions.domain.model.SuscripcionSolicitud;
import com.pausa.api.subscriptions.domain.port.in.GetCurrentSubscriptionUseCase;
import com.pausa.api.subscriptions.domain.port.in.ManageSubscriptionRequestsUseCase;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Controlador REST para consultar el estado y permisos de la suscripción del kiosco autenticado
 * y gestionar solicitudes comerciales desde Configuración -> Mi Plan.
 * Deriva company_id y user_id exclusivamente del JWT.
 */
@RestController
@RequestMapping("/api/v1/suscripcion")
public class SubscriptionController {

    private final GetCurrentSubscriptionUseCase getCurrentSubscriptionUseCase;
    private final ManageSubscriptionRequestsUseCase manageSubscriptionRequestsUseCase;

    public SubscriptionController(
            GetCurrentSubscriptionUseCase getCurrentSubscriptionUseCase,
            ManageSubscriptionRequestsUseCase manageSubscriptionRequestsUseCase
    ) {
        this.getCurrentSubscriptionUseCase = getCurrentSubscriptionUseCase;
        this.manageSubscriptionRequestsUseCase = manageSubscriptionRequestsUseCase;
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

    public record ContractablePlanResponse(
            String codigo,
            String nombre,
            String descripcion,
            BigDecimal precio_mensual,
            Map<String, Object> features
    ) {
        static ContractablePlanResponse from(ManageSubscriptionRequestsUseCase.ContractablePlanView v) {
            return new ContractablePlanResponse(
                    v.codigo(),
                    v.nombre(),
                    v.descripcion(),
                    v.precioMensual(),
                    v.features()
            );
        }
    }

    public record CreateSubscriptionRequestBody(
            String tipo,
            @Size(max = 30) String plan_solicitado_codigo,
            Integer dias_solicitados,
            @Size(max = 200) String referencia_pago,
            @Size(max = 2000) String motivo
    ) {
    }

    public record SubscriptionRequestResponse(
            Long id,
            Long company_id,
            Long suscripcion_id,
            String tipo,
            String estado,
            String plan_solicitado_codigo,
            Integer dias_solicitados,
            String referencia_pago,
            String motivo,
            String respuesta_admin,
            Long solicitado_por_user_id,
            Long resuelto_por_user_id,
            Instant resuelto_at,
            Instant created_at,
            Instant updated_at
    ) {
        static SubscriptionRequestResponse from(SuscripcionSolicitud s) {
            return new SubscriptionRequestResponse(
                    s.id(),
                    s.companyId(),
                    s.suscripcionId(),
                    s.tipo().name(),
                    s.estado().name(),
                    s.planSolicitadoCodigo(),
                    s.diasSolicitados(),
                    s.referenciaPago(),
                    s.motivo(),
                    s.respuestaAdmin(),
                    s.solicitadoPorUserId(),
                    s.resueltoPorUserId(),
                    s.resueltoAt(),
                    s.createdAt(),
                    s.updatedAt()
            );
        }
    }

    @GetMapping("/actual")
    public ResponseEntity<CurrentSubscriptionResponse> getCurrentSubscription() {
        return ResponseEntity.ok(CurrentSubscriptionResponse.from(
                getCurrentSubscriptionUseCase.getCurrentSubscription()
        ));
    }

    @GetMapping("/planes")
    public ResponseEntity<List<ContractablePlanResponse>> listContractablePlans() {
        List<ContractablePlanResponse> planes = manageSubscriptionRequestsUseCase.listContractablePlans().stream()
                .map(ContractablePlanResponse::from)
                .toList();
        return ResponseEntity.ok(planes);
    }

    @GetMapping("/solicitudes")
    public ResponseEntity<List<SubscriptionRequestResponse>> listRequests() {
        List<SubscriptionRequestResponse> solicitudes = manageSubscriptionRequestsUseCase
                .listCurrentCompanyRequests().stream()
                .map(SubscriptionRequestResponse::from)
                .toList();
        return ResponseEntity.ok(solicitudes);
    }

    @PostMapping("/solicitudes")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SubscriptionRequestResponse> createRequest(
            @RequestBody CreateSubscriptionRequestBody body
    ) {
        SuscripcionSolicitud created = manageSubscriptionRequestsUseCase.createRequest(
                new ManageSubscriptionRequestsUseCase.CreateSubscriptionRequestCommand(
                        body.tipo(),
                        body.plan_solicitado_codigo(),
                        body.dias_solicitados(),
                        body.referencia_pago(),
                        body.motivo()
                )
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(SubscriptionRequestResponse.from(created));
    }

    @PatchMapping("/solicitudes/{id}/cancelar")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SubscriptionRequestResponse> cancelRequest(@PathVariable Long id) {
        SuscripcionSolicitud cancelled = manageSubscriptionRequestsUseCase.cancelRequest(id);
        return ResponseEntity.ok(SubscriptionRequestResponse.from(cancelled));
    }
}
