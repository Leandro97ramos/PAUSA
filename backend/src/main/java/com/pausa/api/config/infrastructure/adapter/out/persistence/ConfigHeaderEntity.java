package com.pausa.api.config.infrastructure.adapter.out.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "configuracion_cabecera")
public class ConfigHeaderEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "config_type_id", nullable = false)
    private Long configTypeId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "config_type_id", insertable = false, updatable = false)
    private ConfigTypeEntity configType;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, unique = true, length = 50)
    private String code;

    @Column(nullable = false)
    private boolean visible = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public ConfigHeaderEntity() {
    }

    public ConfigHeaderEntity(Long configTypeId, String name, String code, boolean visible) {
        this.configTypeId = configTypeId;
        this.name = name;
        this.code = code;
        this.visible = visible;
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Long getConfigTypeId() {
        return configTypeId;
    }

    public ConfigTypeEntity getConfigType() {
        return configType;
    }

    public String getName() {
        return name;
    }

    public String getCode() {
        return code;
    }

    public boolean isVisible() {
        return visible;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
