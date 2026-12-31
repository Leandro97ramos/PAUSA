package com.pausa.api.subscriptions.infrastructure.adapter.in.web;

import com.pausa.api.subscriptions.domain.port.in.ManageSubscriptionUseCase;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Controlador privado exclusivo para el dueño de la plataforma PAUSA (SUPER_ADMIN, RN-SUS-04).
 */
@RestController
@RequestMapping("/api/v1/super-admin")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class SuperAdminSubscriptionController {

    private final ManageSubscriptionUseCase manageSubscriptionUseCase;

    public SuperAdminSubscriptionController(ManageSubscriptionUseCase manageSubscriptionUseCase) {
        this.manageSubscriptionUseCase = manageSubscriptionUseCase;
    }

    public record RenewSubscriptionRequest(
            Integer dias,
            @Size(max = 200) String referencia_pago,
            @Size(max = 1000) String motivo
    ) {
    }

    public record UpdatePlanRequest(
            @Size(max = 30) String plan_codigo,
            Map<String, Object> overrides_features,
            @Size(max = 1000) String motivo
    ) {
    }

    public record ChangeStatusRequest(
            String estado,
            @Size(max = 1000) String motivo
    ) {
    }

    public record SuperAdminKpisResponse(
            long total_kioscos,
            long activos,
            long en_trial,
            long en_gracia,
            long por_vencer_7d,
            long suspendidos
    ) {
        static SuperAdminKpisResponse from(ManageSubscriptionUseCase.SuperAdminKpis k) {
            return new SuperAdminKpisResponse(
                    k.totalKioscos(),
                    k.activos(),
                    k.enTrial(),
                    k.enGracia(),
                    k.porVencer7d(),
                    k.suspendidos()
            );
        }
    }

    public record PlanOptionResponse(
            Long id,
            String codigo,
            String nombre,
            String descripcion,
            Map<String, Object> features
    ) {
        static PlanOptionResponse from(ManageSubscriptionUseCase.PlanOption p) {
            return new PlanOptionResponse(p.id(), p.codigo(), p.nombre(), p.descripcion(), p.features());
        }
    }

    public record KioskSubscriptionResponse(
            Long company_id,
            String company_nombre,
            String cuit,
            String direccion,
            String telefono,
            String admin_email,
            String admin_username,
            long empleados_activos,
            Long suscripcion_id,
            String plan_codigo,
            String plan_nombre,
            String estado_persistido,
            String estado_efectivo,
            Instant fecha_inicio,
            Instant fecha_vencimiento,
            int dias_gracia,
            long dias_restantes,
            long dias_gracia_restantes,
            boolean solo_lectura,
            Map<String, Object> overrides_features,
            Map<String, Object> features_efectivas
    ) {
        static KioskSubscriptionResponse from(ManageSubscriptionUseCase.KioskSubscriptionSummary s) {
            return new KioskSubscriptionResponse(
                    s.companyId(),
                    s.companyNombre(),
                    s.cuit(),
                    s.direccion(),
                    s.telefono(),
                    s.adminEmail(),
                    s.adminUsername(),
                    s.empleadosActivos(),
                    s.suscripcionId(),
                    s.planCodigo(),
                    s.planNombre(),
                    s.estadoPersistido().name(),
                    s.estadoEfectivo().name(),
                    s.fechaInicio(),
                    s.fechaVencimiento(),
                    s.diasGracia(),
                    s.diasRestantes(),
                    s.diasGraciaRestantes(),
                    s.soloLectura(),
                    s.overridesFeatures(),
                    s.featuresEfectivas()
            );
        }
    }

    public record PagedKiosksResponse(
            List<KioskSubscriptionResponse> items,
            int page,
            int size,
            long total_elements,
            int total_pages,
            SuperAdminKpisResponse kpis,
            List<PlanOptionResponse> planes_disponibles
    ) {
        static PagedKiosksResponse from(ManageSubscriptionUseCase.PagedKiosksView v) {
            return new PagedKiosksResponse(
                    v.items().stream().map(KioskSubscriptionResponse::from).toList(),
                    v.page(),
                    v.size(),
                    v.totalElements(),
                    v.totalPages(),
                    SuperAdminKpisResponse.from(v.kpis()),
                    v.planesDisponibles().stream().map(PlanOptionResponse::from).toList()
            );
        }
    }

    public record SubscriptionHistoryEntryResponse(
            Long id,
            Long suscripcion_id,
            Long company_id,
            String tipo_evento,
            String plan_anterior_codigo,
            String plan_nuevo_codigo,
            Integer dias_agregados,
            String referencia_pago,
            String motivo,
            Long actor_user_id,
            String actor_nombre,
            Instant created_at
    ) {
        static SubscriptionHistoryEntryResponse from(ManageSubscriptionUseCase.SubscriptionHistoryEntryView e) {
            return new SubscriptionHistoryEntryResponse(
                    e.id(),
                    e.suscripcionId(),
                    e.companyId(),
                    e.tipoEvento(),
                    e.planAnteriorCodigo(),
                    e.planNuevoCodigo(),
                    e.diasAgregados(),
                    e.referenciaPago(),
                    e.motivo(),
                    e.actorUserId(),
                    e.actorNombre(),
                    e.createdAt()
            );
        }
    }

    @GetMapping("/kioscos")
    public ResponseEntity<PagedKiosksResponse> listKiosks(
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) Integer venceEnDias,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        var result = manageSubscriptionUseCase.listKiosks(
                new ManageSubscriptionUseCase.ListKiosksFilter(estado, venceEnDias, q, page, size)
        );
        return ResponseEntity.ok(PagedKiosksResponse.from(result));
    }

    @PostMapping("/kioscos/{companyId}/renovar")
    public ResponseEntity<KioskSubscriptionResponse> renewSubscription(
            @PathVariable Long companyId,
            @RequestBody RenewSubscriptionRequest request
    ) {
        int dias = request.dias() != null ? request.dias() : 0;
        var updated = manageSubscriptionUseCase.renewSubscription(
                companyId,
                new ManageSubscriptionUseCase.RenewSubscriptionCommand(
                        dias,
                        request.referencia_pago(),
                        request.motivo()
                )
        );
        return ResponseEntity.ok(KioskSubscriptionResponse.from(updated));
    }

    @PatchMapping("/kioscos/{companyId}/plan")
    public ResponseEntity<KioskSubscriptionResponse> updatePlan(
            @PathVariable Long companyId,
            @RequestBody UpdatePlanRequest request
    ) {
        var updated = manageSubscriptionUseCase.updatePlanAndOverrides(
                companyId,
                new ManageSubscriptionUseCase.UpdatePlanCommand(
                        request.plan_codigo(),
                        request.overrides_features(),
                        request.motivo()
                )
        );
        return ResponseEntity.ok(KioskSubscriptionResponse.from(updated));
    }

    @PostMapping("/kioscos/{companyId}/estado")
    public ResponseEntity<KioskSubscriptionResponse> changeStatus(
            @PathVariable Long companyId,
            @RequestBody ChangeStatusRequest request
    ) {
        var updated = manageSubscriptionUseCase.changeStatus(
                companyId,
                new ManageSubscriptionUseCase.ChangeStatusCommand(
                        request.estado(),
                        request.motivo()
                )
        );
        return ResponseEntity.ok(KioskSubscriptionResponse.from(updated));
    }

    @GetMapping("/kioscos/{companyId}/historial")
    public ResponseEntity<List<SubscriptionHistoryEntryResponse>> getHistory(@PathVariable Long companyId) {
        List<SubscriptionHistoryEntryResponse> items = manageSubscriptionUseCase.getHistory(companyId).stream()
                .map(SubscriptionHistoryEntryResponse::from)
                .toList();
        return ResponseEntity.ok(items);
    }
}
