package com.pausa.api.config.infrastructure.adapter.out.persistence;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;

@Entity
@Table(name = "configuracion_detalle")
public class ConfigDetailEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "config_header_id", nullable = false)
    private Long configHeaderId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "config_header_id", insertable = false, updatable = false)
    private ConfigHeaderEntity header;

    @Column(name = "company_id")
    private Long companyId;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(nullable = false, length = 50)
    private String code;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "parent")
    private Long parentId;

    @Column(name = "system_parameter", nullable = false)
    private boolean systemParameter;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> attribute;

    @Column(nullable = false)
    private boolean visible = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getConfigHeaderId() { return configHeaderId; }
    public void setConfigHeaderId(Long configHeaderId) { this.configHeaderId = configHeaderId; }
    public ConfigHeaderEntity getHeader() { return header; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }
    public boolean isSystemParameter() { return systemParameter; }
    public void setSystemParameter(boolean systemParameter) { this.systemParameter = systemParameter; }
    public Map<String, Object> getAttribute() { return attribute; }
    public void setAttribute(Map<String, Object> attribute) { this.attribute = attribute; }
    public boolean isVisible() { return visible; }
    public void setVisible(boolean visible) { this.visible = visible; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
