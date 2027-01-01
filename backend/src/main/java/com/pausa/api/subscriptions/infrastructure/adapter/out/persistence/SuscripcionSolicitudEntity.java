package com.pausa.api.subscriptions.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "suscripcion_solicitudes")
public class SuscripcionSolicitudEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "suscripcion_id", nullable = false)
    private Long suscripcionId;

    @Column(nullable = false, length = 30)
    private String tipo;

    @Column(nullable = false, length = 20)
    private String estado = "PENDIENTE";

    @Column(name = "plan_solicitado_codigo", length = 30)
    private String planSolicitadoCodigo;

    @Column(name = "dias_solicitados")
    private Integer diasSolicitados;

    @Column(name = "referencia_pago", length = 200)
    private String referenciaPago;

    @Column(columnDefinition = "TEXT")
    private String motivo;

    @Column(name = "respuesta_admin", columnDefinition = "TEXT")
    private String respuestaAdmin;

    @Column(name = "solicitado_por_user_id", nullable = false)
    private Long solicitadoPorUserId;

    @Column(name = "resuelto_por_user_id")
    private Long resueltoPorUserId;

    @Column(name = "resuelto_at")
    private Instant resueltoAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSuscripcionId() { return suscripcionId; }
    public void setSuscripcionId(Long suscripcionId) { this.suscripcionId = suscripcionId; }
    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public String getPlanSolicitadoCodigo() { return planSolicitadoCodigo; }
    public void setPlanSolicitadoCodigo(String planSolicitadoCodigo) { this.planSolicitadoCodigo = planSolicitadoCodigo; }
    public Integer getDiasSolicitados() { return diasSolicitados; }
    public void setDiasSolicitados(Integer diasSolicitados) { this.diasSolicitados = diasSolicitados; }
    public String getReferenciaPago() { return referenciaPago; }
    public void setReferenciaPago(String referenciaPago) { this.referenciaPago = referenciaPago; }
    public String getMotivo() { return motivo; }
    public void setMotivo(String motivo) { this.motivo = motivo; }
    public String getRespuestaAdmin() { return respuestaAdmin; }
    public void setRespuestaAdmin(String respuestaAdmin) { this.respuestaAdmin = respuestaAdmin; }
    public Long getSolicitadoPorUserId() { return solicitadoPorUserId; }
    public void setSolicitadoPorUserId(Long solicitadoPorUserId) { this.solicitadoPorUserId = solicitadoPorUserId; }
    public Long getResueltoPorUserId() { return resueltoPorUserId; }
    public void setResueltoPorUserId(Long resueltoPorUserId) { this.resueltoPorUserId = resueltoPorUserId; }
    public Instant getResueltoAt() { return resueltoAt; }
    public void setResueltoAt(Instant resueltoAt) { this.resueltoAt = resueltoAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
