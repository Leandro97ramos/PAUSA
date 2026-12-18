package com.pausa.api.sales.infrastructure.adapter.out.persistence;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "ventas_rapidas_pendientes")
public class QuickSalePendingEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "detalle_venta_id", nullable = false, unique = true)
    private SaleDetailEntity detalleVenta;

    @Column(name = "monto_original", nullable = false, precision = 19, scale = 4)
    private BigDecimal montoOriginal;

    @Column(name = "saldo_pendiente", nullable = false, precision = 19, scale = 4)
    private BigDecimal saldoPendiente;

    @Column(nullable = false, length = 20)
    private String estado = "EN_ESPERA";

    @Column(name = "conciliado_por_user_id")
    private Long conciliadoPorUserId;

    @Column(name = "conciliado_at")
    private Instant conciliadoAt;

    @OneToMany(mappedBy = "ventaRapida", cascade = CascadeType.ALL, orphanRemoval = false, fetch = FetchType.EAGER)
    @OrderBy("id ASC")
    private List<QuickSaleImputationEntity> imputaciones = new ArrayList<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public SaleDetailEntity getDetalleVenta() { return detalleVenta; }
    public void setDetalleVenta(SaleDetailEntity detalleVenta) { this.detalleVenta = detalleVenta; }
    public BigDecimal getMontoOriginal() { return montoOriginal; }
    public void setMontoOriginal(BigDecimal montoOriginal) { this.montoOriginal = montoOriginal; }
    public BigDecimal getSaldoPendiente() { return saldoPendiente; }
    public void setSaldoPendiente(BigDecimal saldoPendiente) { this.saldoPendiente = saldoPendiente; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public Long getConciliadoPorUserId() { return conciliadoPorUserId; }
    public void setConciliadoPorUserId(Long conciliadoPorUserId) { this.conciliadoPorUserId = conciliadoPorUserId; }
    public Instant getConciliadoAt() { return conciliadoAt; }
    public void setConciliadoAt(Instant conciliadoAt) { this.conciliadoAt = conciliadoAt; }
    public List<QuickSaleImputationEntity> getImputaciones() { return imputaciones; }
    public void setImputaciones(List<QuickSaleImputationEntity> imputaciones) { this.imputaciones = imputaciones; }
}
