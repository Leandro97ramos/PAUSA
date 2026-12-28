package com.pausa.api.auth.infrastructure.adapter.out.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "empleados")
public class EmployeeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(nullable = false, length = 150)
    private String nombre;

    @Column(name = "rol_operativo", nullable = false, length = 30)
    private String rolOperativo = "CAJERO";

    @Column(name = "pin_rapido_hash", length = 255)
    private String pinRapidoHash;

    @Column(nullable = false)
    private boolean visible = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getRolOperativo() { return rolOperativo; }
    public void setRolOperativo(String rolOperativo) { this.rolOperativo = rolOperativo; }
    public String getPinRapidoHash() { return pinRapidoHash; }
    public void setPinRapidoHash(String pinRapidoHash) { this.pinRapidoHash = pinRapidoHash; }
    public boolean isVisible() { return visible; }
    public void setVisible(boolean visible) { this.visible = visible; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
