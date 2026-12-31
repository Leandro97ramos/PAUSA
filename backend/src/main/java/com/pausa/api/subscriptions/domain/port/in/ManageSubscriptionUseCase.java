package com.pausa.api.subscriptions.domain.port.in;

import com.pausa.api.subscriptions.domain.model.EstadoSuscripcion;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Casos de uso privados de gestión comercial de suscripciones y kioscos (SUPER_ADMIN, US-SUS-04).
 */
public interface ManageSubscriptionUseCase {

    PagedKiosksView listKiosks(ListKiosksFilter filter);

    KioskSubscriptionSummary renewSubscription(Long companyId, RenewSubscriptionCommand command);

    KioskSubscriptionSummary updatePlanAndOverrides(Long companyId, UpdatePlanCommand command);

    KioskSubscriptionSummary changeStatus(Long companyId, ChangeStatusCommand command);

    List<SubscriptionHistoryEntryView> getHistory(Long companyId);

    record ListKiosksFilter(
            String estado,
            Integer venceEnDias,
            String q,
            int page,
            int size
    ) {
    }

    record RenewSubscriptionCommand(
            int dias,
            String referenciaPago,
            String motivo
    ) {
    }

    record UpdatePlanCommand(
            String planCodigo,
            Map<String, Object> overridesFeatures,
            String motivo
    ) {
    }

    record ChangeStatusCommand(
            String estado,
            String motivo
    ) {
    }

    record SuperAdminKpis(
            long totalKioscos,
            long activos,
            long enTrial,
            long enGracia,
            long porVencer7d,
            long suspendidos
    ) {
    }

    record PlanOption(
            Long id,
            String codigo,
            String nombre,
            String descripcion,
            Map<String, Object> features
    ) {
    }

    record KioskSubscriptionSummary(
            Long companyId,
            String companyNombre,
            String cuit,
            String direccion,
            String telefono,
            String adminEmail,
            String adminUsername,
            long empleadosActivos,
            Long suscripcionId,
            String planCodigo,
            String planNombre,
            EstadoSuscripcion estadoPersistido,
            EstadoSuscripcion estadoEfectivo,
            Instant fechaInicio,
            Instant fechaVencimiento,
            int diasGracia,
            long diasRestantes,
            long diasGraciaRestantes,
            boolean soloLectura,
            Map<String, Object> overridesFeatures,
            Map<String, Object> featuresEfectivas
    ) {
    }

    record PagedKiosksView(
            List<KioskSubscriptionSummary> items,
            int page,
            int size,
            long totalElements,
            int totalPages,
            SuperAdminKpis kpis,
            List<PlanOption> planesDisponibles
    ) {
    }

    record SubscriptionHistoryEntryView(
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
            String actorNombre,
            Instant createdAt
    ) {
    }
}
