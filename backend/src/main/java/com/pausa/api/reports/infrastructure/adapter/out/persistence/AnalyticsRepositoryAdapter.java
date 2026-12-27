package com.pausa.api.reports.infrastructure.adapter.out.persistence;

import com.pausa.api.reports.domain.model.SalesSummaryReport;
import com.pausa.api.reports.domain.model.StockValuationReport;
import com.pausa.api.reports.domain.port.out.AnalyticsRepositoryPort;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Adaptador de solo lectura basado en consultas SQL nativas optimizadas sobre costo_unitario_historico (RN-REP-01).
 * No realiza escrituras ni cruza contra historico_precios.
 */
@Component
public class AnalyticsRepositoryAdapter implements AnalyticsRepositoryPort {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public AnalyticsRepositoryAdapter(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<SalesSummaryReport.DailySalesPoint> queryDailySalesAndProfit(
            Long companyId,
            Instant desde,
            Instant hasta,
            Long turnoId,
            Long userId
    ) {
        String sql = """
                WITH ventas_filtradas AS (
                    SELECT v.id, CAST(v.fecha AS DATE) AS dia
                    FROM ventas v
                    WHERE v.company_id = :companyId
                      AND v.estado <> 'ANULADA'
                      AND v.fecha >= :desde
                      AND v.fecha <= :hasta
                      AND (CAST(:turnoId AS BIGINT) IS NULL OR v.turno_id = CAST(:turnoId AS BIGINT))
                      AND (CAST(:userId AS BIGINT) IS NULL OR v.user_id = CAST(:userId AS BIGINT))
                ),
                devoluciones_por_linea AS (
                    SELECT dvd.detalle_venta_id,
                           SUM(dvd.cantidad) AS cant_dev,
                           SUM(dvd.monto_reintegro) AS monto_dev
                    FROM devoluciones_venta_detalle dvd
                    JOIN detalle_ventas dv0 ON dv0.id = dvd.detalle_venta_id
                    JOIN ventas_filtradas vf0 ON vf0.id = dv0.venta_id
                    GROUP BY dvd.detalle_venta_id
                ),
                imputaciones_f10 AS (
                    SELECT vrp.detalle_venta_id,
                           SUM(vri.cantidad * vri.costo_unitario_historico) AS costo_f10
                    FROM ventas_rapidas_imputaciones vri
                    JOIN ventas_rapidas_pendientes vrp ON vrp.id = vri.venta_rapida_id
                    JOIN detalle_ventas dv1 ON dv1.id = vrp.detalle_venta_id
                    JOIN ventas_filtradas vf1 ON vf1.id = dv1.venta_id
                    GROUP BY vrp.detalle_venta_id
                ),
                lineas_calculadas AS (
                    SELECT vf.id AS venta_id,
                           vf.dia,
                           GREATEST(dv.subtotal - COALESCE(ret.monto_dev, 0), 0) AS ingreso_neto,
                           CASE
                               WHEN dv.es_rapido = FALSE
                                   THEN GREATEST(dv.cantidad - COALESCE(ret.cant_dev, 0), 0) * dv.costo_unitario_historico
                               ELSE COALESCE(imp.costo_f10, 0)
                           END AS costo_historico
                    FROM ventas_filtradas vf
                    JOIN detalle_ventas dv ON dv.venta_id = vf.id
                    LEFT JOIN devoluciones_por_linea ret ON ret.detalle_venta_id = dv.id
                    LEFT JOIN imputaciones_f10 imp ON imp.detalle_venta_id = dv.id
                )
                SELECT dia,
                       COUNT(DISTINCT venta_id) AS cantidad_operaciones,
                       COALESCE(SUM(ingreso_neto), 0) AS ventas_netas,
                       COALESCE(SUM(costo_historico), 0) AS costo_mercaderia
                FROM lineas_calculadas
                GROUP BY dia
                ORDER BY dia ASC
                """;

        MapSqlParameterSource params = buildFilterParams(companyId, desde, hasta, turnoId, userId);

        return jdbcTemplate.query(sql, params, (rs, rowNum) -> {
            Date sqlDate = rs.getDate("dia");
            LocalDate localDate = sqlDate != null ? sqlDate.toLocalDate() : LocalDate.now();
            BigDecimal ventas = nz(rs.getBigDecimal("ventas_netas")).setScale(4, RoundingMode.HALF_UP);
            BigDecimal costo = nz(rs.getBigDecimal("costo_mercaderia")).setScale(4, RoundingMode.HALF_UP);
            BigDecimal ganancia = ventas.subtract(costo).setScale(4, RoundingMode.HALF_UP);
            long ops = rs.getLong("cantidad_operaciones");
            return new SalesSummaryReport.DailySalesPoint(localDate, ventas, costo, ganancia, ops);
        });
    }

    @Override
    public List<RawPaymentMethodTotal> queryPaymentMethodTotals(
            Long companyId,
            Instant desde,
            Instant hasta,
            Long turnoId,
            Long userId
    ) {
        String sql = """
                SELECT cd.id AS metodo_id,
                       cd.code AS codigo,
                       cd.name AS nombre,
                       COUNT(DISTINCT v.id) AS cantidad_operaciones,
                       COALESCE(SUM(pv.monto), 0) AS total_recaudado
                FROM pagos_venta pv
                JOIN ventas v ON v.id = pv.venta_id
                JOIN configuracion_detalle cd ON cd.id = pv.metodo_pago_config_id
                WHERE v.company_id = :companyId
                  AND v.estado <> 'ANULADA'
                  AND v.fecha >= :desde
                  AND v.fecha <= :hasta
                  AND (CAST(:turnoId AS BIGINT) IS NULL OR v.turno_id = CAST(:turnoId AS BIGINT))
                  AND (CAST(:userId AS BIGINT) IS NULL OR v.user_id = CAST(:userId AS BIGINT))
                GROUP BY cd.id, cd.code, cd.name
                ORDER BY total_recaudado DESC
                """;

        MapSqlParameterSource params = buildFilterParams(companyId, desde, hasta, turnoId, userId);

        return jdbcTemplate.query(sql, params, (rs, rowNum) -> new RawPaymentMethodTotal(
                rs.getLong("metodo_id"),
                rs.getString("codigo"),
                rs.getString("nombre"),
                nz(rs.getBigDecimal("total_recaudado")),
                rs.getLong("cantidad_operaciones")
        ));
    }

    @Override
    public StockValuationReport queryStockValuation(Long companyId) {
        String summarySql = """
                SELECT
                    COALESCE(SUM(GREATEST(p.stock_actual, 0) * p.precio_costo), 0) AS capital_a_costo,
                    COALESCE(SUM(GREATEST(p.stock_actual, 0) * COALESCE(pp.precio_final, 0)), 0) AS valor_venta_lista_1,
                    COUNT(*) AS total_productos_activos,
                    COALESCE(SUM(CASE WHEN p.stock_actual > 0 AND p.stock_actual <= p.stock_minimo THEN 1 ELSE 0 END), 0) AS productos_stock_bajo,
                    COALESCE(SUM(CASE WHEN p.stock_actual = 0 THEN 1 ELSE 0 END), 0) AS productos_sin_stock,
                    COALESCE(SUM(CASE WHEN p.stock_actual < 0 THEN 1 ELSE 0 END), 0) AS productos_stock_negativo,
                    COALESCE(SUM(CASE WHEN p.stock_actual <= p.stock_minimo THEN 1 ELSE 0 END), 0) AS productos_criticos_total
                FROM productos p
                LEFT JOIN productos_precios pp ON pp.producto_id = p.id AND pp.nro_lista = 1
                WHERE p.company_id = :companyId
                  AND p.visible = TRUE
                """;

        String topCriticalSql = """
                SELECT p.id AS producto_id,
                       e.codigo_barras,
                       e.nombre,
                       p.stock_actual,
                       p.stock_minimo,
                       p.stock_ideal,
                       p.precio_costo
                FROM productos p
                JOIN elementos e ON e.id = p.elemento_id
                WHERE p.company_id = :companyId
                  AND p.visible = TRUE
                  AND p.stock_actual <= p.stock_minimo
                ORDER BY p.stock_actual ASC, (p.stock_ideal - p.stock_actual) DESC
                LIMIT 10
                """;

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("companyId", companyId, Types.BIGINT);

        List<StockValuationReport.CriticalStockItem> topCritico = jdbcTemplate.query(
                topCriticalSql,
                params,
                (rs, rowNum) -> new StockValuationReport.CriticalStockItem(
                        rs.getLong("producto_id"),
                        rs.getString("codigo_barras"),
                        rs.getString("nombre"),
                        nz(rs.getBigDecimal("stock_actual")).setScale(4, RoundingMode.HALF_UP),
                        nz(rs.getBigDecimal("stock_minimo")).setScale(4, RoundingMode.HALF_UP),
                        nz(rs.getBigDecimal("stock_ideal")).setScale(4, RoundingMode.HALF_UP),
                        nz(rs.getBigDecimal("precio_costo")).setScale(4, RoundingMode.HALF_UP)
                )
        );

        return jdbcTemplate.queryForObject(summarySql, params, (rs, rowNum) -> {
            BigDecimal costo = nz(rs.getBigDecimal("capital_a_costo")).setScale(4, RoundingMode.HALF_UP);
            BigDecimal venta = nz(rs.getBigDecimal("valor_venta_lista_1")).setScale(4, RoundingMode.HALF_UP);
            BigDecimal gananciaPotencial = venta.subtract(costo).setScale(4, RoundingMode.HALF_UP);
            return new StockValuationReport(
                    costo,
                    venta,
                    gananciaPotencial,
                    rs.getLong("total_productos_activos"),
                    rs.getLong("productos_stock_bajo"),
                    rs.getLong("productos_sin_stock"),
                    rs.getLong("productos_stock_negativo"),
                    rs.getLong("productos_criticos_total"),
                    topCritico
            );
        });
    }

    @Override
    public List<RawTopProductRow> queryTopProducts(
            Long companyId,
            Instant desde,
            Instant hasta,
            Long turnoId,
            Long userId,
            int limit
    ) {
        String sql = """
                WITH ventas_filtradas AS (
                    SELECT v.id
                    FROM ventas v
                    WHERE v.company_id = :companyId
                      AND v.estado <> 'ANULADA'
                      AND v.fecha >= :desde
                      AND v.fecha <= :hasta
                      AND (CAST(:turnoId AS BIGINT) IS NULL OR v.turno_id = CAST(:turnoId AS BIGINT))
                      AND (CAST(:userId AS BIGINT) IS NULL OR v.user_id = CAST(:userId AS BIGINT))
                ),
                devoluciones_por_linea AS (
                    SELECT dvd.detalle_venta_id,
                           SUM(dvd.cantidad) AS cant_dev,
                           SUM(dvd.monto_reintegro) AS monto_dev
                    FROM devoluciones_venta_detalle dvd
                    JOIN detalle_ventas dv0 ON dv0.id = dvd.detalle_venta_id
                    JOIN ventas_filtradas vf0 ON vf0.id = dv0.venta_id
                    GROUP BY dvd.detalle_venta_id
                ),
                movimientos_producto AS (
                    SELECT dv.producto_id,
                           GREATEST(dv.cantidad - COALESCE(ret.cant_dev, 0), 0) AS unidades,
                           GREATEST(dv.subtotal - COALESCE(ret.monto_dev, 0), 0) AS ingresos,
                           GREATEST(dv.cantidad - COALESCE(ret.cant_dev, 0), 0) * dv.costo_unitario_historico AS costo
                    FROM ventas_filtradas vf
                    JOIN detalle_ventas dv ON dv.venta_id = vf.id
                    LEFT JOIN devoluciones_por_linea ret ON ret.detalle_venta_id = dv.id
                    WHERE dv.es_rapido = FALSE AND dv.producto_id IS NOT NULL
                    UNION ALL
                    SELECT vri.producto_id,
                           vri.cantidad AS unidades,
                           vri.monto_imputado AS ingresos,
                           vri.cantidad * vri.costo_unitario_historico AS costo
                    FROM ventas_filtradas vf
                    JOIN detalle_ventas dv2 ON dv2.venta_id = vf.id
                    JOIN ventas_rapidas_pendientes vrp ON vrp.detalle_venta_id = dv2.id
                    JOIN ventas_rapidas_imputaciones vri ON vri.venta_rapida_id = vrp.id
                )
                SELECT p.id AS producto_id,
                       e.codigo_barras,
                       e.nombre,
                       cat.name AS categoria_nombre,
                       COALESCE(SUM(mp.unidades), 0) AS unidades_vendidas,
                       COALESCE(SUM(mp.ingresos), 0) AS ingresos_netos,
                       COALESCE(SUM(mp.costo), 0) AS costo_historico_total
                FROM movimientos_producto mp
                JOIN productos p ON p.id = mp.producto_id
                JOIN elementos e ON e.id = p.elemento_id
                JOIN configuracion_detalle cat ON cat.id = e.categoria_id
                WHERE mp.unidades > 0
                  AND p.company_id = :companyId
                GROUP BY p.id, e.codigo_barras, e.nombre, cat.name
                ORDER BY unidades_vendidas DESC, ingresos_netos DESC
                LIMIT :limite
                """;

        MapSqlParameterSource params = buildFilterParams(companyId, desde, hasta, turnoId, userId)
                .addValue("limite", limit, Types.INTEGER);

        return jdbcTemplate.query(sql, params, (rs, rowNum) -> new RawTopProductRow(
                rs.getLong("producto_id"),
                rs.getString("codigo_barras"),
                rs.getString("nombre"),
                rs.getString("categoria_nombre"),
                nz(rs.getBigDecimal("unidades_vendidas")),
                nz(rs.getBigDecimal("ingresos_netos")),
                nz(rs.getBigDecimal("costo_historico_total"))
        ));
    }

    private static MapSqlParameterSource buildFilterParams(
            Long companyId,
            Instant desde,
            Instant hasta,
            Long turnoId,
            Long userId
    ) {
        return new MapSqlParameterSource()
                .addValue("companyId", companyId, Types.BIGINT)
                .addValue("desde", Timestamp.from(desde), Types.TIMESTAMP)
                .addValue("hasta", Timestamp.from(hasta), Types.TIMESTAMP)
                .addValue("turnoId", turnoId, Types.BIGINT)
                .addValue("userId", userId, Types.BIGINT);
    }

    private static BigDecimal nz(BigDecimal v) {
        return v != null ? v : BigDecimal.ZERO;
    }
}
