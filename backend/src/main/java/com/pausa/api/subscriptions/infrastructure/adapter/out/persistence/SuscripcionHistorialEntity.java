package com.pausa.api.subscriptions.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "suscripcion_historial")
public class SuscripcionHistorialEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "suscripcion_id", nullable = false)
    private Long suscripcionId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "tipo_evento", nullable = false, length = 30)
    private String tipoEvento;

    @Column(name = "plan_anterior_codigo", length = 30)
    private String planAnteriorCodigo;

    @Column(name = "plan_nuevo_codigo", length = 30)
    private String planNuevoCodigo;

    @Column(name = "dias_agregados")
    private Integer diasAgregados;

    @Column(name = "referencia_pago", length = 200)
    private String referenciaPago;

    @Column(columnDefinition = "TEXT")
    private String motivo;

    @Column(name = "actor_user_id")
    private Long actorUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getSuscripcionId() { return suscripcionId; }
    public void setSuscripcionId(Long suscripcionId) { this.suscripcionId = suscripcionId; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getTipoEvento() { return tipoEvento; }
    public void setTipoEvento(String tipoEvento) { this.tipoEvento = tipoEvento; }
    public String getPlanAnteriorCodigo() { return planAnteriorCodigo; }
    public void setPlanAnteriorCodigo(String planAnteriorCodigo) { this.planAnteriorCodigo = planAnteriorCodigo; }
    public String getPlanNuevoCodigo() { return planNuevoCodigo; }
    public void setPlanNuevoCodigo(String planNuevoCodigo) { this.planNuevoCodigo = planNuevoCodigo; }
    public Integer getDiasAgregados() { return diasAgregados; }
    public void setDiasAgregados(Integer diasAgregados) { this.diasAgregados = diasAgregados; }
    public String getReferenciaPago() { return referenciaPago; }
    public void setReferenciaPago(String referenciaPago) { this.referenciaPago = referenciaPago; }
    public String getMotivo() { return motivo; }
    public void setMotivo(String motivo) { this.motivo = motivo; }
    public Long getActorUserId() { return actorUserId; }
    public void setActorUserId(Long actorUserId) { this.actorUserId = actorUserId; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
