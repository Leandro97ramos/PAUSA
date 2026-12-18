package com.pausa.api.inventory.infrastructure.adapter.out.persistence;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "productos_precios")
public class ProductPriceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_id", nullable = false)
    private ProductEntity producto;

    @Column(name = "nro_lista", nullable = false)
    private int nroLista;

    @Column(name = "margen_utilidad", nullable = false, precision = 12, scale = 4)
    private BigDecimal margenUtilidad;

    @Column(name = "precio_final", nullable = false, precision = 19, scale = 4)
    private BigDecimal precioFinal;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public ProductEntity getProducto() { return producto; }
    public void setProducto(ProductEntity producto) { this.producto = producto; }
    public int getNroLista() { return nroLista; }
    public void setNroLista(int nroLista) { this.nroLista = nroLista; }
    public BigDecimal getMargenUtilidad() { return margenUtilidad; }
    public void setMargenUtilidad(BigDecimal margenUtilidad) { this.margenUtilidad = margenUtilidad; }
    public BigDecimal getPrecioFinal() { return precioFinal; }
    public void setPrecioFinal(BigDecimal precioFinal) { this.precioFinal = precioFinal; }
}
