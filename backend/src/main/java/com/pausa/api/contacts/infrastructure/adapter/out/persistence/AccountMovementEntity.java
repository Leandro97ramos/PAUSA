package com.pausa.api.contacts.infrastructure.adapter.out.persistence;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "cuenta_corriente_movimientos")
public class AccountMovementEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "cliente_id", nullable = false)
    private Long clienteId;

    @Column(name = "venta_id")
    private Long ventaId;

    @Column(name = "caja_sesion_id")
    private Long cajaSesionId;

    @Column(name = "metodo_pago_config_id")
    private Long metodoPagoConfigId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "tipo_movimiento", nullable = false, length = 20)
    private String tipoMovimiento;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal monto;

    @Column(columnDefinition = "TEXT")
    private String descripcion;

    @Column(nullable = false)
    private Instant fecha = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getClienteId() { return clienteId; }
    public void setClienteId(Long clienteId) { this.clienteId = clienteId; }
    public Long getVentaId() { return ventaId; }
    public void setVentaId(Long ventaId) { this.ventaId = ventaId; }
    public Long getCajaSesionId() { return cajaSesionId; }
    public void setCajaSesionId(Long cajaSesionId) { this.cajaSesionId = cajaSesionId; }
    public Long getMetodoPagoConfigId() { return metodoPagoConfigId; }
    public void setMetodoPagoConfigId(Long metodoPagoConfigId) { this.metodoPagoConfigId = metodoPagoConfigId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getTipoMovimiento() { return tipoMovimiento; }
    public void setTipoMovimiento(String tipoMovimiento) { this.tipoMovimiento = tipoMovimiento; }
    public BigDecimal getMonto() { return monto; }
    public void setMonto(BigDecimal monto) { this.monto = monto; }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
    public Instant getFecha() { return fecha; }
    public void setFecha(Instant fecha) { this.fecha = fecha; }
}
