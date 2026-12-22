package com.pausa.api.treasury.infrastructure.adapter.out.persistence;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "retiros_caja_fuerte")
public class SafeBoxWithdrawalEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "caja_sesion_id", nullable = false)
    private Long cajaSesionId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal monto;

    @Column(name = "fecha_retiro", nullable = false)
    private Instant fechaRetiro = Instant.now();

    @Column(columnDefinition = "TEXT")
    private String observaciones;

    @Column(name = "sync_status", nullable = false, length = 20)
    private String syncStatus = "PENDIENTE_SYNC";

    @Column(name = "sync_intentos", nullable = false)
    private int syncIntentos = 0;

    @Column(name = "fecha_sincronizacion")
    private Instant fechaSincronizacion;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCajaSesionId() { return cajaSesionId; }
    public void setCajaSesionId(Long cajaSesionId) { this.cajaSesionId = cajaSesionId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public BigDecimal getMonto() { return monto; }
    public void setMonto(BigDecimal monto) { this.monto = monto; }
    public Instant getFechaRetiro() { return fechaRetiro; }
    public void setFechaRetiro(Instant fechaRetiro) { this.fechaRetiro = fechaRetiro; }
    public String getObservaciones() { return observaciones; }
    public void setObservaciones(String observaciones) { this.observaciones = observaciones; }
    public String getSyncStatus() { return syncStatus; }
    public void setSyncStatus(String syncStatus) { this.syncStatus = syncStatus; }
    public int getSyncIntentos() { return syncIntentos; }
    public void setSyncIntentos(int syncIntentos) { this.syncIntentos = syncIntentos; }
    public Instant getFechaSincronizacion() { return fechaSincronizacion; }
    public void setFechaSincronizacion(Instant fechaSincronizacion) { this.fechaSincronizacion = fechaSincronizacion; }
}
