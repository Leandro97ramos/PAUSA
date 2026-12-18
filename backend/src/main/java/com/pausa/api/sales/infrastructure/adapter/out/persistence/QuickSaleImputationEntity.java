package com.pausa.api.sales.infrastructure.adapter.out.persistence;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "ventas_rapidas_imputaciones")
public class QuickSaleImputationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "venta_rapida_id", nullable = false)
    private QuickSalePendingEntity ventaRapida;

    @Column(name = "producto_id", nullable = false)
    private Long productoId;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal cantidad;

    @Column(name = "monto_imputado", nullable = false, precision = 19, scale = 4)
    private BigDecimal montoImputado;

    @Column(name = "costo_unitario_historico", nullable = false, precision = 19, scale = 4)
    private BigDecimal costoUnitarioHistorico = BigDecimal.ZERO;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public QuickSalePendingEntity getVentaRapida() { return ventaRapida; }
    public void setVentaRapida(QuickSalePendingEntity ventaRapida) { this.ventaRapida = ventaRapida; }
    public Long getProductoId() { return productoId; }
    public void setProductoId(Long productoId) { this.productoId = productoId; }
    public BigDecimal getCantidad() { return cantidad; }
    public void setCantidad(BigDecimal cantidad) { this.cantidad = cantidad; }
    public BigDecimal getMontoImputado() { return montoImputado; }
    public void setMontoImputado(BigDecimal montoImputado) { this.montoImputado = montoImputado; }
    public BigDecimal getCostoUnitarioHistorico() { return costoUnitarioHistorico; }
    public void setCostoUnitarioHistorico(BigDecimal costoUnitarioHistorico) { this.costoUnitarioHistorico = costoUnitarioHistorico; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
