package com.pausa.api.sales.infrastructure.adapter.out.persistence;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "pagos_venta")
public class SalePaymentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "venta_id", nullable = false)
    private SaleEntity venta;

    @Column(name = "metodo_pago_config_id", nullable = false)
    private Long metodoPagoConfigId;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal monto;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public SaleEntity getVenta() { return venta; }
    public void setVenta(SaleEntity venta) { this.venta = venta; }
    public Long getMetodoPagoConfigId() { return metodoPagoConfigId; }
    public void setMetodoPagoConfigId(Long metodoPagoConfigId) { this.metodoPagoConfigId = metodoPagoConfigId; }
    public BigDecimal getMonto() { return monto; }
    public void setMonto(BigDecimal monto) { this.monto = monto; }
}
