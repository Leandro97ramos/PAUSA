package com.pausa.api.inventory.infrastructure.adapter.out.persistence;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "historico_precios")
public class PriceHistoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "producto_id", nullable = false)
    private Long productoId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "precio_costo_anterior", nullable = false, precision = 19, scale = 4)
    private BigDecimal precioCostoAnterior;

    @Column(name = "precio_costo_nuevo", nullable = false, precision = 19, scale = 4)
    private BigDecimal precioCostoNuevo;

    @Column(name = "precio_lista1_anterior", precision = 19, scale = 4)
    private BigDecimal precioLista1Anterior;

    @Column(name = "precio_lista1_nuevo", precision = 19, scale = 4)
    private BigDecimal precioLista1Nuevo;

    @Column(length = 100)
    private String motivo;

    @Column(name = "fecha_cambio", nullable = false)
    private Instant fechaCambio = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getProductoId() { return productoId; }
    public void setProductoId(Long productoId) { this.productoId = productoId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public BigDecimal getPrecioCostoAnterior() { return precioCostoAnterior; }
    public void setPrecioCostoAnterior(BigDecimal precioCostoAnterior) { this.precioCostoAnterior = precioCostoAnterior; }
    public BigDecimal getPrecioCostoNuevo() { return precioCostoNuevo; }
    public void setPrecioCostoNuevo(BigDecimal precioCostoNuevo) { this.precioCostoNuevo = precioCostoNuevo; }
    public BigDecimal getPrecioLista1Anterior() { return precioLista1Anterior; }
    public void setPrecioLista1Anterior(BigDecimal precioLista1Anterior) { this.precioLista1Anterior = precioLista1Anterior; }
    public BigDecimal getPrecioLista1Nuevo() { return precioLista1Nuevo; }
    public void setPrecioLista1Nuevo(BigDecimal precioLista1Nuevo) { this.precioLista1Nuevo = precioLista1Nuevo; }
    public String getMotivo() { return motivo; }
    public void setMotivo(String motivo) { this.motivo = motivo; }
    public Instant getFechaCambio() { return fechaCambio; }
    public void setFechaCambio(Instant fechaCambio) { this.fechaCambio = fechaCambio; }
}
