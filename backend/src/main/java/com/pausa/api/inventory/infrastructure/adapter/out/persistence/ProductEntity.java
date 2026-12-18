package com.pausa.api.inventory.infrastructure.adapter.out.persistence;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "productos")
public class ProductEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "elemento_id", nullable = false)
    private ElementEntity elemento;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "proveedor_id")
    private Long proveedorId;

    @Column(name = "iva_config_id")
    private Long ivaConfigId;

    @Column(name = "precio_costo", nullable = false, precision = 19, scale = 4)
    private BigDecimal precioCosto = BigDecimal.ZERO;

    @Column(name = "stock_actual", nullable = false, precision = 19, scale = 4)
    private BigDecimal stockActual = BigDecimal.ZERO;

    @Column(name = "stock_minimo", nullable = false, precision = 19, scale = 4)
    private BigDecimal stockMinimo = BigDecimal.ZERO;

    @Column(name = "stock_ideal", nullable = false, precision = 19, scale = 4)
    private BigDecimal stockIdeal = BigDecimal.ZERO;

    @Column(length = 100)
    private String ubicacion;

    @Column(nullable = false)
    private boolean visible = true;

    @Version
    @Column(nullable = false)
    private Long version = 0L;

    @Column(name = "precio_actualizado_at", nullable = false)
    private Instant precioActualizadoAt = Instant.now();

    @Column(name = "ultima_venta_at")
    private Instant ultimaVentaAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @OneToMany(mappedBy = "producto", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("nroLista ASC")
    private List<ProductPriceEntity> listasPrecios = new ArrayList<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public ElementEntity getElemento() { return elemento; }
    public void setElemento(ElementEntity elemento) { this.elemento = elemento; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getProveedorId() { return proveedorId; }
    public void setProveedorId(Long proveedorId) { this.proveedorId = proveedorId; }
    public Long getIvaConfigId() { return ivaConfigId; }
    public void setIvaConfigId(Long ivaConfigId) { this.ivaConfigId = ivaConfigId; }
    public BigDecimal getPrecioCosto() { return precioCosto; }
    public void setPrecioCosto(BigDecimal precioCosto) { this.precioCosto = precioCosto; }
    public BigDecimal getStockActual() { return stockActual; }
    public void setStockActual(BigDecimal stockActual) { this.stockActual = stockActual; }
    public BigDecimal getStockMinimo() { return stockMinimo; }
    public void setStockMinimo(BigDecimal stockMinimo) { this.stockMinimo = stockMinimo; }
    public BigDecimal getStockIdeal() { return stockIdeal; }
    public void setStockIdeal(BigDecimal stockIdeal) { this.stockIdeal = stockIdeal; }
    public String getUbicacion() { return ubicacion; }
    public void setUbicacion(String ubicacion) { this.ubicacion = ubicacion; }
    public boolean isVisible() { return visible; }
    public void setVisible(boolean visible) { this.visible = visible; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
    public Instant getPrecioActualizadoAt() { return precioActualizadoAt; }
    public void setPrecioActualizadoAt(Instant precioActualizadoAt) { this.precioActualizadoAt = precioActualizadoAt; }
    public Instant getUltimaVentaAt() { return ultimaVentaAt; }
    public void setUltimaVentaAt(Instant ultimaVentaAt) { this.ultimaVentaAt = ultimaVentaAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public List<ProductPriceEntity> getListasPrecios() { return listasPrecios; }
    public void setListasPrecios(List<ProductPriceEntity> listasPrecios) { this.listasPrecios = listasPrecios; }
}
