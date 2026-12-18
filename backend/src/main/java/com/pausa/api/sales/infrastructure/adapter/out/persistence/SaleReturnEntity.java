package com.pausa.api.sales.infrastructure.adapter.out.persistence;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "devoluciones_venta")
public class SaleReturnEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "venta_id", nullable = false)
    private Long ventaId;

    @Column(name = "turno_id", nullable = false)
    private Long turnoId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "motivo_devolucion_config_id", nullable = false)
    private Long motivoDevolucionConfigId;

    @Column(name = "metodo_reintegro_config_id", nullable = false)
    private Long metodoReintegroConfigId;

    @Column(name = "reintegro_stock", nullable = false)
    private boolean reintegroStock;

    @Column(name = "monto_devuelto", nullable = false, precision = 19, scale = 4)
    private BigDecimal montoDevuelto;

    @Column(columnDefinition = "TEXT")
    private String observaciones;

    @Column(nullable = false)
    private Instant fecha = Instant.now();

    @OneToMany(mappedBy = "devolucion", cascade = CascadeType.ALL, orphanRemoval = false, fetch = FetchType.EAGER)
    @OrderBy("id ASC")
    private List<SaleReturnDetailEntity> detalles = new ArrayList<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getVentaId() { return ventaId; }
    public void setVentaId(Long ventaId) { this.ventaId = ventaId; }
    public Long getTurnoId() { return turnoId; }
    public void setTurnoId(Long turnoId) { this.turnoId = turnoId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getMotivoDevolucionConfigId() { return motivoDevolucionConfigId; }
    public void setMotivoDevolucionConfigId(Long motivoDevolucionConfigId) { this.motivoDevolucionConfigId = motivoDevolucionConfigId; }
    public Long getMetodoReintegroConfigId() { return metodoReintegroConfigId; }
    public void setMetodoReintegroConfigId(Long metodoReintegroConfigId) { this.metodoReintegroConfigId = metodoReintegroConfigId; }
    public boolean isReintegroStock() { return reintegroStock; }
    public void setReintegroStock(boolean reintegroStock) { this.reintegroStock = reintegroStock; }
    public BigDecimal getMontoDevuelto() { return montoDevuelto; }
    public void setMontoDevuelto(BigDecimal montoDevuelto) { this.montoDevuelto = montoDevuelto; }
    public String getObservaciones() { return observaciones; }
    public void setObservaciones(String observaciones) { this.observaciones = observaciones; }
    public Instant getFecha() { return fecha; }
    public void setFecha(Instant fecha) { this.fecha = fecha; }
    public List<SaleReturnDetailEntity> getDetalles() { return detalles; }
    public void setDetalles(List<SaleReturnDetailEntity> detalles) { this.detalles = detalles; }
}
