package com.pausa.api.treasury.infrastructure.adapter.out.persistence;

import com.pausa.api.shared.domain.exception.ResourceNotFoundException;
import com.pausa.api.treasury.domain.model.CashMovement;
import com.pausa.api.treasury.domain.model.CashSession;
import com.pausa.api.treasury.domain.port.in.TreasuryUseCase;
import com.pausa.api.treasury.domain.port.out.ActiveCashSessionPort;
import com.pausa.api.treasury.domain.port.out.CashMovementRepositoryPort;
import com.pausa.api.treasury.domain.port.out.CashSessionRepositoryPort;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Component
public class TreasuryPersistenceAdapter implements
        CashSessionRepositoryPort,
        CashMovementRepositoryPort,
        ActiveCashSessionPort {

    private final CashSessionJpaRepository cashSessionRepository;
    private final CashMovementJpaRepository cashMovementRepository;
    private final NamedParameterJdbcTemplate jdbc;

    public TreasuryPersistenceAdapter(
            CashSessionJpaRepository cashSessionRepository,
            CashMovementJpaRepository cashMovementRepository,
            NamedParameterJdbcTemplate jdbc
    ) {
        this.cashSessionRepository = cashSessionRepository;
        this.cashMovementRepository = cashMovementRepository;
        this.jdbc = jdbc;
    }

    @Override
    public Optional<CashSession> findByTurnoId(Long turnoId) {
        return cashSessionRepository.findByTurnoId(turnoId).map(this::toSessionDomain);
    }

    @Override
    public Optional<CashSession> findById(Long id) {
        return cashSessionRepository.findById(id).map(this::toSessionDomain);
    }

    @Override
    public CashSession save(CashSession session) {
        CashSessionEntity entity = session.id() != null
                ? cashSessionRepository.findById(session.id()).orElseGet(CashSessionEntity::new)
                : new CashSessionEntity();

        entity.setCompanyId(session.companyId());
        entity.setTurnoId(session.turnoId());
        entity.setUserId(session.userId());
        entity.setFechaApertura(session.fechaApertura());
        entity.setSaldoInicial(session.saldoInicial());
        entity.setFechaCierre(session.fechaCierre());
        entity.setSaldoFinalTeorico(session.saldoFinalTeorico());
        entity.setSaldoFinalReal(session.saldoFinalReal());
        entity.setDiferencia(session.diferencia());
        entity.setDetalleBilletes(session.detalleBilletes());
        entity.setEstado(session.estado().name());

        return toSessionDomain(cashSessionRepository.save(entity));
    }

    @Override
    public CashMovement save(CashMovement movement) {
        CashMovementEntity entity = new CashMovementEntity();
        entity.setCajaSesionId(movement.cajaSesionId());
        entity.setUserId(movement.userId());
        entity.setTipoMovimientoConfigId(movement.tipoMovimientoConfigId());
        entity.setDestino(movement.destino());
        entity.setEsIngreso(movement.esIngreso());
        entity.setMonto(movement.monto());
        entity.setDescripcion(movement.descripcion());
        entity.setReferenciaExterna(movement.referenciaExterna());
        entity.setComprobanteUrl(movement.comprobanteUrl());
        entity.setFechaMovimiento(movement.fechaMovimiento());

        return toMovementDomain(cashMovementRepository.save(entity));
    }

    @Override
    public List<CashMovement> findByCajaSesionIdOrderByFechaDesc(Long cajaSesionId) {
        return cashMovementRepository.findAllByCajaSesionIdOrderByFechaMovimientoDesc(cajaSesionId)
                .stream()
                .map(this::toMovementDomain)
                .toList();
    }

    @Override
    public BigDecimal sumByCajaSesionIdAndEsIngreso(Long cajaSesionId, boolean esIngreso) {
        BigDecimal sum = cashMovementRepository.sumByCajaSesionIdAndEsIngreso(cajaSesionId, esIngreso);
        return sum != null ? sum : BigDecimal.ZERO;
    }

    @Override
    public TreasuryUseCase.PagedMovementsView searchMovements(
            Long companyId,
            TreasuryUseCase.MovementSearchFilter filter,
            int page,
            int size
    ) {
        String rawTipo = filter.tipo() != null ? filter.tipo().trim().toUpperCase(Locale.ROOT) : "TODOS";
        String normalizedTipo = rawTipo.isBlank() ? "TODOS" : rawTipo;
        boolean includeCashMovements = !"RETIRO_CAJA_FUERTE".equals(normalizedTipo);
        boolean includeSafeBox = "RETIRO_CAJA_FUERTE".equals(normalizedTipo)
                || ("TODOS".equals(normalizedTipo) && !Boolean.FALSE.equals(filter.incluirRetiros()));

        StringBuilder unionSql = new StringBuilder();
        if (includeCashMovements) {
            unionSql.append("""
                    SELECT cm.id AS id,
                           'CAJA_MOVIMIENTO' AS origen,
                           CASE WHEN cm.es_ingreso THEN 'INGRESO' ELSE 'EGRESO' END AS tipo,
                           cm.caja_sesion_id AS caja_sesion_id,
                           cs.turno_id AS turno_id,
                           t.jornada_id AS jornada_id,
                           cm.user_id AS user_id,
                           t.empleado_id AS empleado_id,
                           COALESCE(e.nombre, u.nombre, 'Operador') AS empleado_nombre,
                           cm.es_ingreso AS es_ingreso,
                           cm.monto AS monto,
                           cm.destino AS destino,
                           cm.descripcion AS descripcion,
                           cm.tipo_movimiento_config_id AS tipo_movimiento_config_id,
                           cd.name AS tipo_movimiento_nombre,
                           cm.referencia_externa AS referencia_externa,
                           CAST(NULL AS VARCHAR) AS sync_status,
                           cm.fecha_movimiento AS fecha_movimiento
                    FROM caja_movimientos cm
                    JOIN caja_sesiones cs ON cs.id = cm.caja_sesion_id
                    JOIN turnos t ON t.id = cs.turno_id
                    LEFT JOIN empleados e ON e.id = t.empleado_id
                    LEFT JOIN usuarios u ON u.id = cm.user_id
                    LEFT JOIN configuracion_detalle cd ON cd.id = cm.tipo_movimiento_config_id
                    WHERE cs.company_id = :companyId
                    """);
        }
        if (includeSafeBox) {
            if (!unionSql.isEmpty()) {
                unionSql.append("\nUNION ALL\n");
            }
            unionSql.append("""
                    SELECT r.id AS id,
                           'RETIRO_CAJA_FUERTE' AS origen,
                           'RETIRO_CAJA_FUERTE' AS tipo,
                           r.caja_sesion_id AS caja_sesion_id,
                           cs.turno_id AS turno_id,
                           t.jornada_id AS jornada_id,
                           r.user_id AS user_id,
                           t.empleado_id AS empleado_id,
                           COALESCE(e.nombre, u.nombre, 'Operador') AS empleado_nombre,
                           FALSE AS es_ingreso,
                           r.monto AS monto,
                           'Caja Fuerte' AS destino,
                           COALESCE(NULLIF(TRIM(r.observaciones), ''), 'Retiro a Caja Fuerte') AS descripcion,
                           CAST(NULL AS BIGINT) AS tipo_movimiento_config_id,
                           'Retiro a Caja Fuerte' AS tipo_movimiento_nombre,
                           CONCAT('RET-', r.id) AS referencia_externa,
                           r.sync_status AS sync_status,
                           r.fecha_retiro AS fecha_movimiento
                    FROM retiros_caja_fuerte r
                    JOIN caja_sesiones cs ON cs.id = r.caja_sesion_id
                    JOIN turnos t ON t.id = cs.turno_id
                    LEFT JOIN empleados e ON e.id = t.empleado_id
                    LEFT JOIN usuarios u ON u.id = r.user_id
                    WHERE cs.company_id = :companyId
                    """);
        }

        if (unionSql.isEmpty()) {
            BigDecimal zero = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
            return new TreasuryUseCase.PagedMovementsView(List.of(), page, size, 0L, 0, zero, zero, zero, zero);
        }

        MapSqlParameterSource params = new MapSqlParameterSource("companyId", companyId);
        StringBuilder whereClause = new StringBuilder(" WHERE 1=1");

        if (filter.turnoId() != null) {
            whereClause.append(" AND turno_id = :turnoId");
            params.addValue("turnoId", filter.turnoId(), Types.BIGINT);
        }
        if (filter.jornadaId() != null) {
            whereClause.append(" AND jornada_id = :jornadaId");
            params.addValue("jornadaId", filter.jornadaId(), Types.BIGINT);
        }
        if (filter.desde() != null) {
            whereClause.append(" AND fecha_movimiento >= :desde");
            params.addValue("desde", Timestamp.from(filter.desde()), Types.TIMESTAMP);
        }
        if (filter.hasta() != null) {
            whereClause.append(" AND fecha_movimiento <= :hasta");
            params.addValue("hasta", Timestamp.from(filter.hasta()), Types.TIMESTAMP);
        }
        if ("INGRESO".equals(normalizedTipo) || "EGRESO".equals(normalizedTipo) || "RETIRO_CAJA_FUERTE".equals(normalizedTipo)) {
            whereClause.append(" AND tipo = :tipo");
            params.addValue("tipo", normalizedTipo, Types.VARCHAR);
        }
        if (filter.destino() != null && !filter.destino().isBlank()) {
            whereClause.append(" AND REPLACE(LOWER(TRIM(COALESCE(destino, ''))), '_', ' ') = REPLACE(LOWER(TRIM(:destino)), '_', ' ')");
            params.addValue("destino", filter.destino().trim(), Types.VARCHAR);
        }
        if (filter.tipoMovimientoConfigId() != null) {
            whereClause.append(" AND tipo_movimiento_config_id = :tipoMovimientoConfigId");
            params.addValue("tipoMovimientoConfigId", filter.tipoMovimientoConfigId(), Types.BIGINT);
        }
        if (filter.empleadoId() != null) {
            whereClause.append(" AND empleado_id = :empleadoId");
            params.addValue("empleadoId", filter.empleadoId(), Types.BIGINT);
        }
        if (filter.q() != null && !filter.q().isBlank()) {
            String qPattern = "%" + filter.q().trim().toLowerCase(Locale.ROOT) + "%";
            whereClause.append("""
                     AND (
                        LOWER(COALESCE(descripcion, '')) LIKE :qPattern
                        OR LOWER(COALESCE(referencia_externa, '')) LIKE :qPattern
                        OR LOWER(COALESCE(destino, '')) LIKE :qPattern
                     )
                    """);
            params.addValue("qPattern", qPattern, Types.VARCHAR);
        }

        String cte = "WITH movs AS (\n" + unionSql + "\n)\n";

        record Agg(long count, BigDecimal totalIngresos, BigDecimal totalEgresos, BigDecimal totalRetiros) {}
        Agg agg = jdbc.queryForObject(
                cte + """
                        SELECT COUNT(*) AS cnt,
                               COALESCE(SUM(CASE WHEN tipo = 'INGRESO' THEN monto ELSE 0 END), 0) AS total_ingresos,
                               COALESCE(SUM(CASE WHEN tipo IN ('EGRESO', 'RETIRO_CAJA_FUERTE') THEN monto ELSE 0 END), 0) AS total_egresos,
                               COALESCE(SUM(CASE WHEN tipo = 'RETIRO_CAJA_FUERTE' THEN monto ELSE 0 END), 0) AS total_retiros
                        FROM movs
                        """ + whereClause,
                params,
                (rs, rowNum) -> new Agg(
                        rs.getLong("cnt"),
                        scale4(rs.getBigDecimal("total_ingresos")),
                        scale4(rs.getBigDecimal("total_egresos")),
                        scale4(rs.getBigDecimal("total_retiros"))
                )
        );

        long totalElements = agg != null ? agg.count() : 0L;
        BigDecimal totalIngresos = agg != null ? agg.totalIngresos() : scale4(BigDecimal.ZERO);
        BigDecimal totalEgresos = agg != null ? agg.totalEgresos() : scale4(BigDecimal.ZERO);
        BigDecimal totalRetiros = agg != null ? agg.totalRetiros() : scale4(BigDecimal.ZERO);
        BigDecimal saldoNeto = totalIngresos.subtract(totalEgresos).setScale(4, RoundingMode.HALF_UP);
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / size);

        if (totalElements == 0) {
            return new TreasuryUseCase.PagedMovementsView(
                    List.of(), page, size, 0L, 0, totalIngresos, totalEgresos, totalRetiros, saldoNeto
            );
        }

        params.addValue("limit", size, Types.INTEGER);
        params.addValue("offset", (long) page * size, Types.BIGINT);

        List<TreasuryUseCase.MovementHistoryItemView> items = jdbc.query(
                cte + "SELECT * FROM movs" + whereClause + " ORDER BY fecha_movimiento DESC, id DESC LIMIT :limit OFFSET :offset",
                params,
                (rs, rowNum) -> {
                    Timestamp ts = rs.getTimestamp("fecha_movimiento");
                    Instant fecha = ts != null ? ts.toInstant() : null;
                    Long jornadaId = rs.getObject("jornada_id") != null ? rs.getLong("jornada_id") : null;
                    Long empleadoId = rs.getObject("empleado_id") != null ? rs.getLong("empleado_id") : null;
                    Long tipoConfigId = rs.getObject("tipo_movimiento_config_id") != null ? rs.getLong("tipo_movimiento_config_id") : null;
                    return new TreasuryUseCase.MovementHistoryItemView(
                            rs.getLong("id"),
                            rs.getString("origen"),
                            rs.getString("tipo"),
                            rs.getLong("caja_sesion_id"),
                            rs.getLong("turno_id"),
                            jornadaId,
                            rs.getLong("user_id"),
                            empleadoId,
                            rs.getString("empleado_nombre"),
                            rs.getBoolean("es_ingreso"),
                            scale4(rs.getBigDecimal("monto")),
                            rs.getString("destino"),
                            rs.getString("descripcion"),
                            tipoConfigId,
                            rs.getString("tipo_movimiento_nombre"),
                            rs.getString("referencia_externa"),
                            rs.getString("sync_status"),
                            fecha
                    );
                }
        );

        return new TreasuryUseCase.PagedMovementsView(
                items,
                page,
                size,
                totalElements,
                totalPages,
                totalIngresos,
                totalEgresos,
                totalRetiros,
                saldoNeto
        );
    }

    private static BigDecimal scale4(BigDecimal val) {
        return (val != null ? val : BigDecimal.ZERO).setScale(4, RoundingMode.HALF_UP);
    }

    @Override
    public Long requireOpenCashSessionIdByTurno(Long turnoId) {
        return cashSessionRepository.findByTurnoId(turnoId)
                .map(CashSessionEntity::getId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "CAJ_SESSION_NOT_FOUND",
                        "Sesión de caja no encontrada para el turno activo " + turnoId
                ));
    }

    private CashSession toSessionDomain(CashSessionEntity e) {
        return new CashSession(
                e.getId(),
                e.getCompanyId(),
                e.getTurnoId(),
                e.getUserId(),
                e.getFechaApertura(),
                e.getSaldoInicial(),
                e.getFechaCierre(),
                e.getSaldoFinalTeorico(),
                e.getSaldoFinalReal(),
                e.getDiferencia(),
                e.getDetalleBilletes(),
                CashSession.CashSessionStatus.valueOf(e.getEstado())
        );
    }

    private CashMovement toMovementDomain(CashMovementEntity e) {
        return new CashMovement(
                e.getId(),
                e.getCajaSesionId(),
                e.getUserId(),
                e.getTipoMovimientoConfigId(),
                e.getDestino(),
                e.isEsIngreso(),
                e.getMonto(),
                e.getDescripcion(),
                e.getReferenciaExterna(),
                e.getComprobanteUrl(),
                e.getFechaMovimiento()
        );
    }
}
