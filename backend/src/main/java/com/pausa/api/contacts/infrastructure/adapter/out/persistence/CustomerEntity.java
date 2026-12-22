package com.pausa.api.contacts.infrastructure.adapter.out.persistence;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "clientes")
public class CustomerEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(nullable = false, length = 255)
    private String nombre;

    @Column(length = 50)
    private String telefono;

    @Column(name = "tipo_cliente_config_id")
    private Long tipoClienteConfigId;

    @Column(name = "estado_credito_config_id")
    private Long estadoCreditoConfigId;

    @Column(name = "limite_credito", nullable = false, precision = 19, scale = 4)
    private BigDecimal limiteCredito = BigDecimal.ZERO;

    @Column(name = "saldo_actual", nullable = false, precision = 19, scale = 4)
    private BigDecimal saldoActual = BigDecimal.ZERO;

    @Column(nullable = false)
    private boolean visible = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = telefono; }
    public Long getTipoClienteConfigId() { return tipoClienteConfigId; }
    public void setTipoClienteConfigId(Long tipoClienteConfigId) { this.tipoClienteConfigId = tipoClienteConfigId; }
    public Long getEstadoCreditoConfigId() { return estadoCreditoConfigId; }
    public void setEstadoCreditoConfigId(Long estadoCreditoConfigId) { this.estadoCreditoConfigId = estadoCreditoConfigId; }
    public BigDecimal getLimiteCredito() { return limiteCredito; }
    public void setLimiteCredito(BigDecimal limiteCredito) { this.limiteCredito = limiteCredito; }
    public BigDecimal getSaldoActual() { return saldoActual; }
    public void setSaldoActual(BigDecimal saldoActual) { this.saldoActual = saldoActual; }
    public boolean isVisible() { return visible; }
    public void setVisible(boolean visible) { this.visible = visible; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
