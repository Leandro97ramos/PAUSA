package com.pausa.api.sales.infrastructure.adapter.out.persistence;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "detalle_ventas")
public class SaleDetailEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "venta_id", nullable = false)
    private SaleEntity venta;

    @Column(name = "producto_id")
    private Long productoId;

    @Column(name = "descripcion_manual", length = 255)
    private String descripcionManual;

    @Column(name = "es_rapido", nullable = false)
    private boolean esRapido;

    @Column(name = "nro_lista", nullable = false)
    private int nroLista = 1;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal cantidad;

    @Column(name = "precio_unitario_aplicado", nullable = false, precision = 19, scale = 4)
    private BigDecimal precioUnitarioAplicado;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal descuento = BigDecimal.ZERO;

    @Column(name = "costo_unitario_historico", nullable = false, precision = 19, scale = 4)
    private BigDecimal costoUnitarioHistorico = BigDecimal.ZERO;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal subtotal;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public SaleEntity getVenta() { return venta; }
    public void setVenta(SaleEntity venta) { this.venta = venta; }
    public Long getProductoId() { return productoId; }
    public void setProductoId(Long productoId) { this.productoId = productoId; }
    public String getDescripcionManual() { return descripcionManual; }
    public void setDescripcionManual(String descripcionManual) { this.descripcionManual = descripcionManual; }
    public boolean isEsRapido() { return esRapido; }
    public void setEsRapido(boolean esRapido) { this.esRapido = esRapido; }
    public int getNroLista() { return nroLista; }
    public void setNroLista(int nroLista) { this.nroLista = nroLista; }
    public BigDecimal getCantidad() { return cantidad; }
    public void setCantidad(BigDecimal cantidad) { this.cantidad = cantidad; }
    public BigDecimal getPrecioUnitarioAplicado() { return precioUnitarioAplicado; }
    public void setPrecioUnitarioAplicado(BigDecimal precioUnitarioAplicado) { this.precioUnitarioAplicado = precioUnitarioAplicado; }
    public BigDecimal getDescuento() { return descuento; }
    public void setDescuento(BigDecimal descuento) { this.descuento = descuento; }
    public BigDecimal getCostoUnitarioHistorico() { return costoUnitarioHistorico; }
    public void setCostoUnitarioHistorico(BigDecimal costoUnitarioHistorico) { this.costoUnitarioHistorico = costoUnitarioHistorico; }
    public BigDecimal getSubtotal() { return subtotal; }
    public void setSubtotal(BigDecimal subtotal) { this.subtotal = subtotal; }
}
