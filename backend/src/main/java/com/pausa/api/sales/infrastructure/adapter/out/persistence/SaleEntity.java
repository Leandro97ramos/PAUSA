package com.pausa.api.sales.infrastructure.adapter.out.persistence;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "ventas")
public class SaleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "turno_id", nullable = false)
    private Long turnoId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "cliente_id")
    private Long clienteId;

    @Column(name = "nro_comprobante", length = 50)
    private String nroComprobante;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal total;

    @Column(nullable = false, length = 20)
    private String estado = "CONFIRMADA";

    @Column(nullable = false)
    private Instant fecha = Instant.now();

    @OneToMany(mappedBy = "venta", cascade = CascadeType.ALL, orphanRemoval = false, fetch = FetchType.EAGER)
    @OrderBy("id ASC")
    private List<SaleDetailEntity> detalles = new ArrayList<>();

    @OneToMany(mappedBy = "venta", cascade = CascadeType.ALL, orphanRemoval = false, fetch = FetchType.EAGER)
    @OrderBy("id ASC")
    private List<SalePaymentEntity> pagos = new ArrayList<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getTurnoId() { return turnoId; }
    public void setTurnoId(Long turnoId) { this.turnoId = turnoId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getClienteId() { return clienteId; }
    public void setClienteId(Long clienteId) { this.clienteId = clienteId; }
    public String getNroComprobante() { return nroComprobante; }
    public void setNroComprobante(String nroComprobante) { this.nroComprobante = nroComprobante; }
    public BigDecimal getTotal() { return total; }
    public void setTotal(BigDecimal total) { this.total = total; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public Instant getFecha() { return fecha; }
    public void setFecha(Instant fecha) { this.fecha = fecha; }
    public List<SaleDetailEntity> getDetalles() { return detalles; }
    public void setDetalles(List<SaleDetailEntity> detalles) { this.detalles = detalles; }
    public List<SalePaymentEntity> getPagos() { return pagos; }
    public void setPagos(List<SalePaymentEntity> pagos) { this.pagos = pagos; }
}
