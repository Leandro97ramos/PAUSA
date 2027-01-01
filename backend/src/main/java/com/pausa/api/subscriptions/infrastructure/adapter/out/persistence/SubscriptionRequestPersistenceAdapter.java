package com.pausa.api.subscriptions.infrastructure.adapter.out.persistence;

import com.pausa.api.subscriptions.domain.model.EstadoSolicitudSuscripcion;
import com.pausa.api.subscriptions.domain.model.SuscripcionSolicitud;
import com.pausa.api.subscriptions.domain.model.TipoSolicitudSuscripcion;
import com.pausa.api.subscriptions.domain.port.out.SubscriptionRequestRepositoryPort;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Component
public class SubscriptionRequestPersistenceAdapter implements SubscriptionRequestRepositoryPort {

    private final SuscripcionSolicitudJpaRepository jpaRepository;

    public SubscriptionRequestPersistenceAdapter(SuscripcionSolicitudJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public SuscripcionSolicitud save(SuscripcionSolicitud solicitud) {
        SuscripcionSolicitudEntity entity = solicitud.id() != null
                ? jpaRepository.findById(solicitud.id()).orElseGet(SuscripcionSolicitudEntity::new)
                : new SuscripcionSolicitudEntity();

        entity.setCompanyId(solicitud.companyId());
        entity.setSuscripcionId(solicitud.suscripcionId());
        entity.setTipo(solicitud.tipo().name());
        entity.setEstado(solicitud.estado().name());
        entity.setPlanSolicitadoCodigo(solicitud.planSolicitadoCodigo());
        entity.setDiasSolicitados(solicitud.diasSolicitados());
        entity.setReferenciaPago(solicitud.referenciaPago());
        entity.setMotivo(solicitud.motivo());
        entity.setRespuestaAdmin(solicitud.respuestaAdmin());
        entity.setSolicitadoPorUserId(solicitud.solicitadoPorUserId());
        entity.setResueltoPorUserId(solicitud.resueltoPorUserId());
        entity.setResueltoAt(solicitud.resueltoAt());
        if (solicitud.id() == null) {
            entity.setCreatedAt(solicitud.createdAt() != null ? solicitud.createdAt() : Instant.now());
        }
        entity.setUpdatedAt(solicitud.updatedAt() != null ? solicitud.updatedAt() : Instant.now());

        return toDomain(jpaRepository.saveAndFlush(entity));
    }

    @Override
    public Optional<SuscripcionSolicitud> findByIdAndCompanyId(Long id, Long companyId) {
        return jpaRepository.findByIdAndCompanyId(id, companyId).map(this::toDomain);
    }

    @Override
    public List<SuscripcionSolicitud> findByCompanyIdOrderByCreatedAtDesc(Long companyId) {
        return jpaRepository.findAllByCompanyIdOrderByCreatedAtDescIdDesc(companyId).stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public boolean existsPendingByCompanyIdAndTipo(Long companyId, TipoSolicitudSuscripcion tipo) {
        return jpaRepository.existsByCompanyIdAndTipoAndEstado(
                companyId,
                tipo.name(),
                EstadoSolicitudSuscripcion.PENDIENTE.name()
        );
    }

    private SuscripcionSolicitud toDomain(SuscripcionSolicitudEntity e) {
        return new SuscripcionSolicitud(
                e.getId(),
                e.getCompanyId(),
                e.getSuscripcionId(),
                TipoSolicitudSuscripcion.valueOf(e.getTipo()),
                EstadoSolicitudSuscripcion.valueOf(e.getEstado()),
                e.getPlanSolicitadoCodigo(),
                e.getDiasSolicitados(),
                e.getReferenciaPago(),
                e.getMotivo(),
                e.getRespuestaAdmin(),
                e.getSolicitadoPorUserId(),
                e.getResueltoPorUserId(),
                e.getResueltoAt(),
                e.getCreatedAt(),
                e.getUpdatedAt()
        );
    }
}
