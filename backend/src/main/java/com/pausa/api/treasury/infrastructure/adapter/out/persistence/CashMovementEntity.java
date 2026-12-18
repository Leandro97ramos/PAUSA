package com.pausa.api.treasury.infrastructure.adapter.out.persistence;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "caja_movimientos")
public class CashMovementEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "caja_sesion_id", nullable = false)
    private Long cajaSesionId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "tipo_movimiento_config_id")
    private Long tipoMovimientoConfigId;

    @Column(length = 100)
    private String destino;

    @Column(name = "es_ingreso", nullable = false)
    private boolean esIngreso;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal monto;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String descripcion;

    @Column(name = "referencia_externa", length = 100)
    private String referenciaExterna;

    @Column(name = "comprobante_url", length = 255)
    private String comprobanteUrl;

    @Column(name = "fecha_movimiento", nullable = false)
    private Instant fechaMovimiento = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCajaSesionId() { return cajaSesionId; }
    public void setCajaSesionId(Long cajaSesionId) { this.cajaSesionId = cajaSesionId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getTipoMovimientoConfigId() { return tipoMovimientoConfigId; }
    public void setTipoMovimientoConfigId(Long tipoMovimientoConfigId) { this.tipoMovimientoConfigId = tipoMovimientoConfigId; }
    public String getDestino() { return destino; }
    public void setDestino(String destino) { this.destino = destino; }
    public boolean isEsIngreso() { return esIngreso; }
    public void setEsIngreso(boolean esIngreso) { this.esIngreso = esIngreso; }
    public BigDecimal getMonto() { return monto; }
    public void setMonto(BigDecimal monto) { this.monto = monto; }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
    public String getReferenciaExterna() { return referenciaExterna; }
    public void setReferenciaExterna(String referenciaExterna) { this.referenciaExterna = referenciaExterna; }
    public String getComprobanteUrl() { return comprobanteUrl; }
    public void setComprobanteUrl(String comprobanteUrl) { this.comprobanteUrl = comprobanteUrl; }
    public Instant getFechaMovimiento() { return fechaMovimiento; }
    public void setFechaMovimiento(Instant fechaMovimiento) { this.fechaMovimiento = fechaMovimiento; }
}
