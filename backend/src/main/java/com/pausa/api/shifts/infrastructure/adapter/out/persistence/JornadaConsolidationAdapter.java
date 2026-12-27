package com.pausa.api.shifts.infrastructure.adapter.out.persistence;

import com.pausa.api.shifts.domain.port.out.JornadaConsolidationPort;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/**
 * Adaptador de solo lectura (SQL nativo) para consolidar métricas de una jornada comercial
 * a través de todos sus turnos, independientemente del cruce de medianoche (00:00 hs).
 */
@Component
public class JornadaConsolidationAdapter implements JornadaConsolidationPort {

    private final NamedParameterJdbcTemplate jdbc;

    public JornadaConsolidationAdapter(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public JornadaMetrics calculateMetrics(Long companyId, List<Long> turnoIds) {
        long pendingQuick = countPendingQuickSales(companyId);
        long pendingSync = countPendingSafeBoxSyncs(companyId);

        if (turnoIds == null || turnoIds.isEmpty()) {
            return new JornadaMetrics(
                    List.of(),
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    pendingQuick,
                    pendingSync
            );
        }

        var params = new MapSqlParameterSource()
                .addValue("companyId", companyId)
                .addValue("turnoIds", turnoIds);

        List<PaymentMethodTotal> ventasPorMedio = jdbc.query("""
                SELECT cd.code AS codigo,
                       cd.name AS nombre,
                       COALESCE(SUM(pv.monto), 0) AS total
                FROM pagos_venta pv
                JOIN ventas v ON v.id = pv.venta_id
                JOIN configuracion_detalle cd ON cd.id = pv.metodo_pago_config_id
                WHERE v.company_id = :companyId
                  AND v.turno_id IN (:turnoIds)
                  AND v.estado <> 'ANULADA'
                GROUP BY cd.code, cd.name
                ORDER BY total DESC, cd.name ASC
                """, params, (rs, rowNum) -> new PaymentMethodTotal(
                rs.getString("codigo"),
                rs.getString("nombre"),
                nz(rs.getBigDecimal("total"))
        ));

        BigDecimal totalIngresos = nz(jdbc.queryForObject("""
                SELECT COALESCE(SUM(cm.monto), 0)
                FROM caja_movimientos cm
                JOIN caja_sesiones cs ON cs.id = cm.caja_sesion_id
                WHERE cs.company_id = :companyId
                  AND cs.turno_id IN (:turnoIds)
                  AND cm.es_ingreso = TRUE
                """, params, BigDecimal.class));

        BigDecimal totalEgresos = nz(jdbc.queryForObject("""
                SELECT COALESCE(SUM(cm.monto), 0)
                FROM caja_movimientos cm
                JOIN caja_sesiones cs ON cs.id = cm.caja_sesion_id
                WHERE cs.company_id = :companyId
                  AND cs.turno_id IN (:turnoIds)
                  AND cm.es_ingreso = FALSE
                """, params, BigDecimal.class));

        BigDecimal totalRetiros = nz(jdbc.queryForObject("""
                SELECT COALESCE(SUM(r.monto), 0)
                FROM retiros_caja_fuerte r
                JOIN caja_sesiones cs ON cs.id = r.caja_sesion_id
                WHERE cs.company_id = :companyId
                  AND cs.turno_id IN (:turnoIds)
                """, params, BigDecimal.class));

        return new JornadaMetrics(
                ventasPorMedio,
                totalIngresos,
                totalEgresos,
                totalRetiros,
                pendingQuick,
                pendingSync
        );
    }

    @Override
    public long countPendingQuickSales(Long companyId) {
        Long count = jdbc.queryForObject("""
                SELECT COUNT(*)
                FROM ventas_rapidas_pendientes vrp
                JOIN detalle_ventas dv ON dv.id = vrp.detalle_venta_id
                JOIN ventas v ON v.id = dv.venta_id
                WHERE v.company_id = :companyId
                  AND vrp.estado = 'EN_ESPERA'
                """, new MapSqlParameterSource("companyId", companyId), Long.class);
        return count != null ? count : 0L;
    }

    @Override
    public long countPendingSafeBoxSyncs(Long companyId) {
        Long count = jdbc.queryForObject("""
                SELECT COUNT(*)
                FROM retiros_caja_fuerte r
                JOIN caja_sesiones cs ON cs.id = r.caja_sesion_id
                WHERE cs.company_id = :companyId
                  AND r.sync_status = 'PENDIENTE_SYNC'
                """, new MapSqlParameterSource("companyId", companyId), Long.class);
        return count != null ? count : 0L;
    }

    private static BigDecimal nz(BigDecimal val) {
        return val != null ? val : BigDecimal.ZERO;
    }
}
