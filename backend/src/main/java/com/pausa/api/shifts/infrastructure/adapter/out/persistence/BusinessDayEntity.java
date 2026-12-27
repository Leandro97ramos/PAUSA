package com.pausa.api.shifts.infrastructure.adapter.out.persistence;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "jornadas_comerciales")
public class BusinessDayEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "abierta_por_user_id", nullable = false)
    private Long abiertaPorUserId;

    @Column(name = "cerrada_por_user_id")
    private Long cerradaPorUserId;

    @Column(name = "abierta_por_empleado_id")
    private Long abiertaPorEmpleadoId;

    @Column(name = "cerrada_por_empleado_id")
    private Long cerradaPorEmpleadoId;

    @Column(name = "fecha_apertura", nullable = false)
    private Instant fechaApertura = Instant.now();

    @Column(name = "fecha_cierre")
    private Instant fechaCierre;

    @Column(name = "fondo_inicial", nullable = false, precision = 19, scale = 4)
    private BigDecimal fondoInicial = BigDecimal.ZERO;

    @Column(name = "saldo_final_consolidado", precision = 19, scale = 4)
    private BigDecimal saldoFinalConsolidado;

    @Column(nullable = false, length = 20)
    private String estado = "ABIERTA";

    @Column(columnDefinition = "TEXT")
    private String observaciones;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getAbiertaPorUserId() { return abiertaPorUserId; }
    public void setAbiertaPorUserId(Long abiertaPorUserId) { this.abiertaPorUserId = abiertaPorUserId; }
    public Long getCerradaPorUserId() { return cerradaPorUserId; }
    public void setCerradaPorUserId(Long cerradaPorUserId) { this.cerradaPorUserId = cerradaPorUserId; }
    public Long getAbiertaPorEmpleadoId() { return abiertaPorEmpleadoId; }
    public void setAbiertaPorEmpleadoId(Long abiertaPorEmpleadoId) { this.abiertaPorEmpleadoId = abiertaPorEmpleadoId; }
    public Long getCerradaPorEmpleadoId() { return cerradaPorEmpleadoId; }
    public void setCerradaPorEmpleadoId(Long cerradaPorEmpleadoId) { this.cerradaPorEmpleadoId = cerradaPorEmpleadoId; }
    public Instant getFechaApertura() { return fechaApertura; }
    public void setFechaApertura(Instant fechaApertura) { this.fechaApertura = fechaApertura; }
    public Instant getFechaCierre() { return fechaCierre; }
    public void setFechaCierre(Instant fechaCierre) { this.fechaCierre = fechaCierre; }
    public BigDecimal getFondoInicial() { return fondoInicial; }
    public void setFondoInicial(BigDecimal fondoInicial) { this.fondoInicial = fondoInicial; }
    public BigDecimal getSaldoFinalConsolidado() { return saldoFinalConsolidado; }
    public void setSaldoFinalConsolidado(BigDecimal saldoFinalConsolidado) { this.saldoFinalConsolidado = saldoFinalConsolidado; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public String getObservaciones() { return observaciones; }
    public void setObservaciones(String observaciones) { this.observaciones = observaciones; }
}
