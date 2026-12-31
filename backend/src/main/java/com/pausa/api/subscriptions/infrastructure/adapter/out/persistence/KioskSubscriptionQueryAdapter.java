package com.pausa.api.subscriptions.infrastructure.adapter.out.persistence;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pausa.api.subscriptions.domain.model.EstadoSuscripcion;
import com.pausa.api.subscriptions.domain.model.Plan;
import com.pausa.api.subscriptions.domain.model.Suscripcion;
import com.pausa.api.subscriptions.domain.port.out.KioskSubscriptionQueryPort;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
public class KioskSubscriptionQueryAdapter implements KioskSubscriptionQueryPort {

    private static final TypeReference<LinkedHashMap<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private static final String BASE_SELECT = """
            SELECT
                c.id AS company_id,
                c.nombre AS company_nombre,
                c.cuit AS company_cuit,
                c.direccion AS company_direccion,
                c.telefono AS company_telefono,
                admin_u.email AS admin_email,
                admin_u.username AS admin_username,
                (
                    SELECT COUNT(*)
                    FROM empleados e
                    WHERE e.company_id = c.id
                      AND e.visible = TRUE
                ) AS empleados_activos,
                s.id AS suscripcion_id,
                s.estado AS sus_estado,
                s.fecha_inicio AS sus_fecha_inicio,
                s.fecha_vencimiento AS sus_fecha_vencimiento,
                s.dias_gracia AS sus_dias_gracia,
                s.overrides_features::text AS sus_overrides_json,
                s.updated_at AS sus_updated_at,
                p.id AS plan_id,
                p.codigo AS plan_codigo,
                p.nombre AS plan_nombre,
                p.descripcion AS plan_descripcion,
                p.precio_mensual AS plan_precio_mensual,
                p.features::text AS plan_features_json,
                p.activo AS plan_activo,
                p.created_at AS plan_created_at,
                p.updated_at AS plan_updated_at
            FROM companies c
            JOIN suscripciones s ON s.company_id = c.id
            JOIN planes p ON p.id = s.plan_id
            LEFT JOIN LATERAL (
                SELECT u.email, u.username
                FROM usuarios u
                WHERE u.company_id = c.id
                  AND u.visible = TRUE
                  AND u.rol = 'ADMIN'
                ORDER BY u.id ASC
                LIMIT 1
            ) admin_u ON TRUE
            """;

    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public KioskSubscriptionQueryAdapter(NamedParameterJdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    @Override
    public List<KioskSubscriptionRecord> findAllKiosksWithSubscriptions() {
        return jdbc.query(BASE_SELECT + " ORDER BY s.fecha_vencimiento ASC, c.id ASC", Map.of(), this::mapRow);
    }

    @Override
    public Optional<KioskSubscriptionRecord> findKioskWithSubscription(Long companyId) {
        List<KioskSubscriptionRecord> rows = jdbc.query(
                BASE_SELECT + " WHERE c.id = :companyId",
                new MapSqlParameterSource("companyId", companyId),
                this::mapRow
        );
        return rows.stream().findFirst();
    }

    private KioskSubscriptionRecord mapRow(ResultSet rs, int rowNum) throws SQLException {
        Plan plan = new Plan(
                rs.getLong("plan_id"),
                rs.getString("plan_codigo"),
                rs.getString("plan_nombre"),
                rs.getString("plan_descripcion"),
                rs.getBigDecimal("plan_precio_mensual"),
                parseJsonMap(rs.getString("plan_features_json")),
                rs.getBoolean("plan_activo"),
                toInstant(rs.getTimestamp("plan_created_at")),
                toInstant(rs.getTimestamp("plan_updated_at"))
        );

        Suscripcion suscripcion = new Suscripcion(
                rs.getLong("suscripcion_id"),
                rs.getLong("company_id"),
                plan.id(),
                plan,
                EstadoSuscripcion.valueOf(rs.getString("sus_estado")),
                toInstant(rs.getTimestamp("sus_fecha_inicio")),
                toInstant(rs.getTimestamp("sus_fecha_vencimiento")),
                rs.getInt("sus_dias_gracia"),
                parseJsonMap(rs.getString("sus_overrides_json")),
                toInstant(rs.getTimestamp("sus_updated_at"))
        );

        return new KioskSubscriptionRecord(
                rs.getLong("company_id"),
                rs.getString("company_nombre"),
                rs.getString("company_cuit"),
                rs.getString("company_direccion"),
                rs.getString("company_telefono"),
                rs.getString("admin_email"),
                rs.getString("admin_username"),
                rs.getLong("empleados_activos"),
                suscripcion
        );
    }

    private Map<String, Object> parseJsonMap(String raw) {
        if (raw == null || raw.isBlank()) {
            return Map.of();
        }
        try {
            Map<String, Object> parsed = objectMapper.readValue(raw, MAP_TYPE);
            return parsed != null ? parsed : Map.of();
        } catch (Exception ex) {
            throw new IllegalStateException("Error deserializando JSONB de suscripciones: " + raw, ex);
        }
    }

    private static Instant toInstant(Timestamp ts) {
        return ts != null ? ts.toInstant() : null;
    }
}
