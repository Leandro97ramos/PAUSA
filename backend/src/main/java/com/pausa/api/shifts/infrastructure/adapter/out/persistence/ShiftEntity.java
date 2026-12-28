package com.pausa.api.shifts.infrastructure.adapter.out.persistence;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "turnos")
public class ShiftEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "empleado_id")
    private Long empleadoId;

    @Column(name = "tipo_turno_config_id", nullable = false)
    private Long tipoTurnoConfigId;

    @Column(name = "jornada_id")
    private Long jornadaId;

    @Column(name = "turno_anterior_id")
    private Long turnoAnteriorId;

    @Column(name = "saldo_heredado", precision = 19, scale = 4)
    private BigDecimal saldoHeredado;

    @Column(name = "fecha_apertura", nullable = false)
    private Instant fechaApertura = Instant.now();

    @Column(name = "fecha_cierre")
    private Instant fechaCierre;

    @Column(nullable = false, length = 20)
    private String estado = "ABIERTO";

    @Column(columnDefinition = "TEXT")
    private String observaciones;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getEmpleadoId() { return empleadoId; }
    public void setEmpleadoId(Long empleadoId) { this.empleadoId = empleadoId; }
    public Long getTipoTurnoConfigId() { return tipoTurnoConfigId; }
    public void setTipoTurnoConfigId(Long tipoTurnoConfigId) { this.tipoTurnoConfigId = tipoTurnoConfigId; }
    public Long getJornadaId() { return jornadaId; }
    public void setJornadaId(Long jornadaId) { this.jornadaId = jornadaId; }
    public Long getTurnoAnteriorId() { return turnoAnteriorId; }
    public void setTurnoAnteriorId(Long turnoAnteriorId) { this.turnoAnteriorId = turnoAnteriorId; }
    public BigDecimal getSaldoHeredado() { return saldoHeredado; }
    public void setSaldoHeredado(BigDecimal saldoHeredado) { this.saldoHeredado = saldoHeredado; }
    public Instant getFechaApertura() { return fechaApertura; }
    public void setFechaApertura(Instant fechaApertura) { this.fechaApertura = fechaApertura; }
    public Instant getFechaCierre() { return fechaCierre; }
    public void setFechaCierre(Instant fechaCierre) { this.fechaCierre = fechaCierre; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public String getObservaciones() { return observaciones; }
    public void setObservaciones(String observaciones) { this.observaciones = observaciones; }
}
