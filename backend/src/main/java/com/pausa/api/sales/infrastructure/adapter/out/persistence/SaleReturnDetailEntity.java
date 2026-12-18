package com.pausa.api.sales.infrastructure.adapter.out.persistence;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "devoluciones_venta_detalle")
public class SaleReturnDetailEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "devolucion_id", nullable = false)
    private SaleReturnEntity devolucion;

    @Column(name = "detalle_venta_id", nullable = false)
    private Long detalleVentaId;

    @Column(name = "producto_id")
    private Long productoId;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal cantidad;

    @Column(name = "monto_reintegro", nullable = false, precision = 19, scale = 4)
    private BigDecimal montoReintegro;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public SaleReturnEntity getDevolucion() { return devolucion; }
    public void setDevolucion(SaleReturnEntity devolucion) { this.devolucion = devolucion; }
    public Long getDetalleVentaId() { return detalleVentaId; }
    public void setDetalleVentaId(Long detalleVentaId) { this.detalleVentaId = detalleVentaId; }
    public Long getProductoId() { return productoId; }
    public void setProductoId(Long productoId) { this.productoId = productoId; }
    public BigDecimal getCantidad() { return cantidad; }
    public void setCantidad(BigDecimal cantidad) { this.cantidad = cantidad; }
    public BigDecimal getMontoReintegro() { return montoReintegro; }
    public void setMontoReintegro(BigDecimal montoReintegro) { this.montoReintegro = montoReintegro; }
}
