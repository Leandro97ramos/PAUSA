package com.pausa.api.subscriptions.infrastructure.adapter.out.persistence;

import com.pausa.api.subscriptions.domain.model.EstadoSuscripcion;
import com.pausa.api.subscriptions.domain.model.Plan;
import com.pausa.api.subscriptions.domain.model.Suscripcion;
import com.pausa.api.subscriptions.domain.model.SuscripcionHistorial;
import com.pausa.api.subscriptions.domain.port.out.PlanRepositoryPort;
import com.pausa.api.subscriptions.domain.port.out.SubscriptionRepositoryPort;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;

@Component
public class SubscriptionPersistenceAdapter implements PlanRepositoryPort, SubscriptionRepositoryPort {

    private final PlanJpaRepository planJpaRepository;
    private final SuscripcionJpaRepository suscripcionJpaRepository;
    private final SuscripcionHistorialJpaRepository historialJpaRepository;

    public SubscriptionPersistenceAdapter(
            PlanJpaRepository planJpaRepository,
            SuscripcionJpaRepository suscripcionJpaRepository,
            SuscripcionHistorialJpaRepository historialJpaRepository
    ) {
        this.planJpaRepository = planJpaRepository;
        this.suscripcionJpaRepository = suscripcionJpaRepository;
        this.historialJpaRepository = historialJpaRepository;
    }

    @Override
    public Optional<Plan> findPlanById(Long id) {
        return planJpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    public Optional<Plan> findPlanByCodigo(String codigo) {
        return planJpaRepository.findByCodigoIgnoreCase(codigo).map(this::toDomain);
    }

    @Override
    public List<Plan> findAllActivePlans() {
        return planJpaRepository.findAllByActivoTrueOrderByIdAsc().stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public List<Plan> findAllPlans() {
        return planJpaRepository.findAllByOrderByIdAsc().stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public Plan savePlan(Plan plan) {
        PlanEntity entity = plan.id() != null
                ? planJpaRepository.findById(plan.id()).orElseGet(PlanEntity::new)
                : new PlanEntity();

        entity.setCodigo(plan.codigo());
        entity.setNombre(plan.nombre());
        entity.setDescripcion(plan.descripcion());
        entity.setPrecioMensual(plan.precioMensual());
        entity.setFeatures(new LinkedHashMap<>(plan.features()));
        entity.setActivo(plan.activo());
        entity.setUpdatedAt(Instant.now());

        return toDomain(planJpaRepository.save(entity));
    }

    @Override
    public Optional<Suscripcion> findByCompanyId(Long companyId) {
        return suscripcionJpaRepository.findByCompanyId(companyId).map(this::toDomain);
    }

    @Override
    public Optional<Suscripcion> findSubscriptionById(Long id) {
        return suscripcionJpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    public List<Suscripcion> findAllSubscriptions() {
        return suscripcionJpaRepository.findAllByOrderByIdAsc().stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public Suscripcion save(Suscripcion suscripcion) {
        PlanEntity planEntity = planJpaRepository.findById(suscripcion.planId())
                .orElseThrow(() -> new IllegalArgumentException(
                        "No existe plan con id: " + suscripcion.planId()));

        SuscripcionEntity entity = suscripcion.id() != null
                ? suscripcionJpaRepository.findById(suscripcion.id()).orElseGet(SuscripcionEntity::new)
                : new SuscripcionEntity();

        entity.setCompanyId(suscripcion.companyId());
        entity.setPlan(planEntity);
        entity.setEstado(suscripcion.estado().name());
        entity.setFechaInicio(suscripcion.fechaInicio());
        entity.setFechaVencimiento(suscripcion.fechaVencimiento());
        entity.setDiasGracia(suscripcion.diasGracia());
        entity.setOverridesFeatures(new LinkedHashMap<>(suscripcion.overridesFeatures()));
        entity.setUpdatedAt(Instant.now());

        return toDomain(suscripcionJpaRepository.saveAndFlush(entity));
    }

    @Override
    public SuscripcionHistorial saveHistorial(SuscripcionHistorial historial) {
        SuscripcionHistorialEntity entity = new SuscripcionHistorialEntity();
        entity.setSuscripcionId(historial.suscripcionId());
        entity.setCompanyId(historial.companyId());
        entity.setTipoEvento(historial.tipoEvento());
        entity.setPlanAnteriorCodigo(historial.planAnteriorCodigo());
        entity.setPlanNuevoCodigo(historial.planNuevoCodigo());
        entity.setDiasAgregados(historial.diasAgregados());
        entity.setReferenciaPago(historial.referenciaPago());
        entity.setMotivo(historial.motivo());
        entity.setActorUserId(historial.actorUserId());
        entity.setCreatedAt(historial.createdAt() != null ? historial.createdAt() : Instant.now());

        return toDomain(historialJpaRepository.save(entity));
    }

    @Override
    public List<SuscripcionHistorial> findHistorialByCompanyId(Long companyId) {
        return historialJpaRepository.findAllByCompanyIdOrderByCreatedAtDescIdDesc(companyId).stream()
                .map(this::toDomain)
                .toList();
    }

    private Plan toDomain(PlanEntity e) {
        return new Plan(
                e.getId(),
                e.getCodigo(),
                e.getNombre(),
                e.getDescripcion(),
                e.getPrecioMensual(),
                e.getFeatures(),
                e.isActivo(),
                e.getCreatedAt(),
                e.getUpdatedAt()
        );
    }

    private Suscripcion toDomain(SuscripcionEntity e) {
        Plan plan = toDomain(e.getPlan());
        return new Suscripcion(
                e.getId(),
                e.getCompanyId(),
                plan.id(),
                plan,
                EstadoSuscripcion.valueOf(e.getEstado()),
                e.getFechaInicio(),
                e.getFechaVencimiento(),
                e.getDiasGracia(),
                e.getOverridesFeatures(),
                e.getUpdatedAt()
        );
    }

    private SuscripcionHistorial toDomain(SuscripcionHistorialEntity e) {
        return new SuscripcionHistorial(
                e.getId(),
                e.getSuscripcionId(),
                e.getCompanyId(),
                e.getTipoEvento(),
                e.getPlanAnteriorCodigo(),
                e.getPlanNuevoCodigo(),
                e.getDiasAgregados(),
                e.getReferenciaPago(),
                e.getMotivo(),
                e.getActorUserId(),
                e.getCreatedAt()
        );
    }
}
