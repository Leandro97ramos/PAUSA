package com.pausa.api.treasury.infrastructure.adapter.out.persistence;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

@Entity
@Table(name = "caja_sesiones")
public class CashSessionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "turno_id", nullable = false, unique = true)
    private Long turnoId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "fecha_apertura", nullable = false)
    private Instant fechaApertura = Instant.now();

    @Column(name = "saldo_inicial", nullable = false, precision = 19, scale = 4)
    private BigDecimal saldoInicial = BigDecimal.ZERO;

    @Column(name = "fecha_cierre")
    private Instant fechaCierre;

    @Column(name = "saldo_final_teorico", precision = 19, scale = 4)
    private BigDecimal saldoFinalTeorico;

    @Column(name = "saldo_final_real", precision = 19, scale = 4)
    private BigDecimal saldoFinalReal;

    @Column(precision = 19, scale = 4)
    private BigDecimal diferencia;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "detalle_billetes", columnDefinition = "jsonb")
    private Map<String, Integer> detalleBilletes;

    @Column(nullable = false, length = 20)
    private String estado = "ABIERTA";

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getTurnoId() { return turnoId; }
    public void setTurnoId(Long turnoId) { this.turnoId = turnoId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Instant getFechaApertura() { return fechaApertura; }
    public void setFechaApertura(Instant fechaApertura) { this.fechaApertura = fechaApertura; }
    public BigDecimal getSaldoInicial() { return saldoInicial; }
    public void setSaldoInicial(BigDecimal saldoInicial) { this.saldoInicial = saldoInicial; }
    public Instant getFechaCierre() { return fechaCierre; }
    public void setFechaCierre(Instant fechaCierre) { this.fechaCierre = fechaCierre; }
    public BigDecimal getSaldoFinalTeorico() { return saldoFinalTeorico; }
    public void setSaldoFinalTeorico(BigDecimal saldoFinalTeorico) { this.saldoFinalTeorico = saldoFinalTeorico; }
    public BigDecimal getSaldoFinalReal() { return saldoFinalReal; }
    public void setSaldoFinalReal(BigDecimal saldoFinalReal) { this.saldoFinalReal = saldoFinalReal; }
    public BigDecimal getDiferencia() { return diferencia; }
    public void setDiferencia(BigDecimal diferencia) { this.diferencia = diferencia; }
    public Map<String, Integer> getDetalleBilletes() { return detalleBilletes; }
    public void setDetalleBilletes(Map<String, Integer> detalleBilletes) { this.detalleBilletes = detalleBilletes; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
}
