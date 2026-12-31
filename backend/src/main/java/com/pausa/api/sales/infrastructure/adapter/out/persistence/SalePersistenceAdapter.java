package com.pausa.api.sales.infrastructure.adapter.out.persistence;

import com.pausa.api.config.domain.port.out.ConfigLookupPort;
import com.pausa.api.inventory.domain.port.out.PosInventoryPort;
import com.pausa.api.sales.domain.model.*;
import com.pausa.api.sales.domain.port.in.SalesQueryUseCase;
import com.pausa.api.sales.domain.port.out.QuickSaleRepositoryPort;
import com.pausa.api.sales.domain.port.out.SaleRepositoryPort;
import com.pausa.api.sales.domain.port.out.SaleReturnRepositoryPort;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.*;

@Component
public class SalePersistenceAdapter implements
        SaleRepositoryPort,
        QuickSaleRepositoryPort,
        SaleReturnRepositoryPort {

    private final SaleJpaRepository saleRepository;
    private final SaleDetailJpaRepository saleDetailRepository;
    private final QuickSalePendingJpaRepository quickSaleRepository;
    private final SaleReturnJpaRepository saleReturnRepository;
    private final ConfigLookupPort configLookupPort;
    private final PosInventoryPort posInventoryPort;
    private final NamedParameterJdbcTemplate jdbc;

    public SalePersistenceAdapter(
            SaleJpaRepository saleRepository,
            SaleDetailJpaRepository saleDetailRepository,
            QuickSalePendingJpaRepository quickSaleRepository,
            SaleReturnJpaRepository saleReturnRepository,
            ConfigLookupPort configLookupPort,
            PosInventoryPort posInventoryPort,
            NamedParameterJdbcTemplate jdbc
    ) {
        this.saleRepository = saleRepository;
        this.saleDetailRepository = saleDetailRepository;
        this.quickSaleRepository = quickSaleRepository;
        this.saleReturnRepository = saleReturnRepository;
        this.configLookupPort = configLookupPort;
        this.posInventoryPort = posInventoryPort;
        this.jdbc = jdbc;
    }

    @Override
    public Sale save(Sale sale) {
        SaleEntity entity = new SaleEntity();
        entity.setCompanyId(sale.companyId());
        entity.setTurnoId(sale.turnoId());
        entity.setUserId(sale.userId());
        entity.setClienteId(sale.clienteId());
        entity.setNroComprobante(sale.nroComprobante());
        entity.setTotal(sale.total());
        entity.setEstado(sale.estado().name());
        entity.setFecha(sale.fecha());

        for (SaleItem item : sale.items()) {
            SaleDetailEntity det = new SaleDetailEntity();
            det.setVenta(entity);
            det.setProductoId(item.productoId());
            det.setDescripcionManual(item.descripcionManual());
            det.setEsRapido(item.esRapido());
            det.setNroLista(item.nroLista());
            det.setCantidad(item.cantidad());
            det.setPrecioUnitarioAplicado(item.precioUnitarioAplicado());
            det.setDescuento(item.descuento());
            det.setCostoUnitarioHistorico(item.costoUnitarioHistorico());
            det.setSubtotal(item.subtotal());
            entity.getDetalles().add(det);
        }

        for (SalePayment payment : sale.pagos()) {
            SalePaymentEntity pe = new SalePaymentEntity();
            pe.setVenta(entity);
            pe.setMetodoPagoConfigId(payment.metodoPagoConfigId());
            pe.setMonto(payment.monto());
            entity.getPagos().add(pe);
        }

        SaleEntity saved = saleRepository.saveAndFlush(entity);
        return toSaleDomain(saved);
    }

    @Override
    public Sale updateStatus(Long saleId, Sale.SaleStatus newStatus) {
        SaleEntity entity = saleRepository.findById(saleId).orElseThrow();
        entity.setEstado(newStatus.name());
        return toSaleDomain(saleRepository.saveAndFlush(entity));
    }

    @Override
    public Optional<Sale> findByIdAndCompanyId(Long saleId, Long companyId) {
        return saleRepository.findByIdAndCompanyId(saleId, companyId).map(entity -> {
            Map<Long, SaleMetadata> meta = loadMetadataBySaleIds(List.of(entity.getId()));
            return toSaleDomain(entity, meta.get(entity.getId()));
        });
    }

    @Override
    public SalesQueryUseCase.PagedSales search(SaleQueryCriteria criteria, int page, int size) {
        StringBuilder fromWhere = new StringBuilder("""
                FROM ventas v
                JOIN turnos t ON t.id = v.turno_id AND t.company_id = :companyId
                LEFT JOIN clientes c ON c.id = v.cliente_id AND c.company_id = :companyId
                WHERE v.company_id = :companyId
                """);

        MapSqlParameterSource params = new MapSqlParameterSource("companyId", criteria.companyId());

        if (criteria.turnoId() != null) {
            fromWhere.append(" AND v.turno_id = :turnoId");
            params.addValue("turnoId", criteria.turnoId(), Types.BIGINT);
        }
        if (criteria.jornadaId() != null) {
            fromWhere.append(" AND t.jornada_id = :jornadaId");
            params.addValue("jornadaId", criteria.jornadaId(), Types.BIGINT);
        }
        if (criteria.empleadoId() != null) {
            fromWhere.append(" AND t.empleado_id = :empleadoId");
            params.addValue("empleadoId", criteria.empleadoId(), Types.BIGINT);
        }
        if (criteria.estado() != null && !criteria.estado().isBlank() && !"TODOS".equalsIgnoreCase(criteria.estado().trim())) {
            fromWhere.append(" AND UPPER(v.estado) = :estado");
            params.addValue("estado", criteria.estado().trim().toUpperCase(Locale.ROOT), Types.VARCHAR);
        }
        if (criteria.desde() != null) {
            fromWhere.append(" AND v.fecha >= :desde");
            params.addValue("desde", Timestamp.from(criteria.desde()), Types.TIMESTAMP);
        }
        if (criteria.hasta() != null) {
            fromWhere.append(" AND v.fecha <= :hasta");
            params.addValue("hasta", Timestamp.from(criteria.hasta()), Types.TIMESTAMP);
        }
        if (criteria.metodoPagoId() != null) {
            fromWhere.append("""
                     AND EXISTS (
                        SELECT 1 FROM pagos_venta pv
                        WHERE pv.venta_id = v.id
                          AND pv.metodo_pago_config_id = :metodoPagoId
                     )
                    """);
            params.addValue("metodoPagoId", criteria.metodoPagoId(), Types.BIGINT);
        }
        if (Boolean.TRUE.equals(criteria.conDevolucion())) {
            fromWhere.append("""
                     AND (
                        v.estado IN ('DEVUELTA_PARCIAL', 'ANULADA')
                        OR EXISTS (SELECT 1 FROM devoluciones_venta d WHERE d.venta_id = v.id)
                     )
                    """);
        }
        if (Boolean.TRUE.equals(criteria.conF10())) {
            fromWhere.append("""
                     AND EXISTS (
                        SELECT 1 FROM detalle_ventas dv
                        WHERE dv.venta_id = v.id
                          AND dv.es_rapido = TRUE
                     )
                    """);
        }
        if (criteria.q() != null && !criteria.q().isBlank()) {
            String trimmed = criteria.q().trim();
            String qNumeric = trimmed.startsWith("#") ? trimmed.substring(1).trim() : trimmed;
            String qPattern = "%" + trimmed.toLowerCase(Locale.ROOT) + "%";
            fromWhere.append("""
                     AND (
                        CAST(v.id AS TEXT) = :qNumeric
                        OR LOWER(COALESCE(v.nro_comprobante, '')) LIKE :qPattern
                        OR LOWER(COALESCE(c.nombre, '')) LIKE :qPattern
                        OR EXISTS (
                            SELECT 1
                            FROM detalle_ventas dv
                            LEFT JOIN productos p ON p.id = dv.producto_id
                            LEFT JOIN elementos el ON el.id = p.elemento_id
                            WHERE dv.venta_id = v.id
                              AND (
                                  LOWER(COALESCE(dv.descripcion_manual, '')) LIKE :qPattern
                                  OR LOWER(COALESCE(el.nombre, '')) LIKE :qPattern
                              )
                        )
                     )
                    """);
            params.addValue("qNumeric", qNumeric, Types.VARCHAR);
            params.addValue("qPattern", qPattern, Types.VARCHAR);
        }

        record AggregateRow(long count, BigDecimal totalMonto) {}
        AggregateRow agg = jdbc.queryForObject(
                "SELECT COUNT(*) AS cnt, COALESCE(SUM(v.total), 0) AS total_monto " + fromWhere,
                params,
                (rs, rowNum) -> new AggregateRow(
                        rs.getLong("cnt"),
                        rs.getBigDecimal("total_monto") != null
                                ? rs.getBigDecimal("total_monto").setScale(4, RoundingMode.HALF_UP)
                                : BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP)
                )
        );

        long totalElements = agg != null ? agg.count() : 0L;
        BigDecimal totalMonto = agg != null ? agg.totalMonto() : BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / size);

        if (totalElements == 0) {
            return new SalesQueryUseCase.PagedSales(List.of(), page, size, 0L, 0, totalMonto);
        }

        params.addValue("limit", size, Types.INTEGER);
        params.addValue("offset", (long) page * size, Types.BIGINT);

        List<Long> ids = jdbc.queryForList(
                "SELECT v.id " + fromWhere + " ORDER BY v.fecha DESC, v.id DESC LIMIT :limit OFFSET :offset",
                params,
                Long.class
        );

        if (ids.isEmpty()) {
            return new SalesQueryUseCase.PagedSales(List.of(), page, size, totalElements, totalPages, totalMonto);
        }

        Map<Long, SaleEntity> entitiesById = new HashMap<>();
        for (SaleEntity entity : saleRepository.findAllById(ids)) {
            entitiesById.put(entity.getId(), entity);
        }
        Map<Long, SaleMetadata> metadataBySaleId = loadMetadataBySaleIds(ids);

        List<Sale> orderedSales = ids.stream()
                .map(entitiesById::get)
                .filter(Objects::nonNull)
                .map(e -> toSaleDomain(e, metadataBySaleId.get(e.getId())))
                .toList();

        return new SalesQueryUseCase.PagedSales(
                orderedSales,
                page,
                size,
                totalElements,
                totalPages,
                totalMonto
        );
    }

    @Override
    public QuickSalePending createPending(Long detalleVentaId, BigDecimal montoOriginal) {
        SaleDetailEntity detRef = saleDetailRepository.findById(detalleVentaId).orElseThrow();
        QuickSalePendingEntity entity = new QuickSalePendingEntity();
        entity.setDetalleVenta(detRef);
        entity.setMontoOriginal(montoOriginal);
        entity.setSaldoPendiente(montoOriginal);
        entity.setEstado(QuickSalePending.QuickSaleStatus.EN_ESPERA.name());
        return toQuickSaleDomain(quickSaleRepository.saveAndFlush(entity));
    }

    @Override
    public Optional<QuickSalePending> findQuickSaleByIdAndCompanyId(Long id, Long companyId) {
        return quickSaleRepository.findByIdAndCompanyId(id, companyId).map(this::toQuickSaleDomain);
    }

    @Override
    public List<QuickSalePending> findByCompanyAndOptionalStatus(Long companyId, String estado) {
        boolean filterEstado = estado != null && !estado.isBlank();
        String safeEstado = filterEstado ? estado.trim().toUpperCase(Locale.ROOT) : "";
        List<QuickSalePendingEntity> entities = quickSaleRepository.findByCompanyAndOptionalStatus(
                companyId, filterEstado, safeEstado
        );
        if (entities.isEmpty()) {
            return List.of();
        }
        List<Long> ventaIds = entities.stream()
                .map(e -> e.getDetalleVenta().getVenta().getId())
                .distinct()
                .toList();
        Map<Long, List<QuickSalePending.PaymentMethodSummary>> paymentsBySaleId = loadPaymentMethodsBySaleIds(ventaIds);
        return entities.stream()
                .map(e -> toQuickSaleDomain(
                        e,
                        paymentsBySaleId.getOrDefault(e.getDetalleVenta().getVenta().getId(), List.of())
                ))
                .toList();
    }

    @Override
    public QuickSalePending saveReconciliation(QuickSalePending updated) {
        QuickSalePendingEntity entity = quickSaleRepository.findById(updated.id()).orElseThrow();
        entity.setSaldoPendiente(updated.saldoPendiente());
        entity.setEstado(updated.estado().name());
        entity.setConciliadoPorUserId(updated.conciliadoPorUserId());
        entity.setConciliadoAt(updated.conciliadoAt());

        if (updated.imputaciones() != null) {
            for (QuickSaleImputation imp : updated.imputaciones()) {
                if (imp.id() == null) {
                    QuickSaleImputationEntity ie = new QuickSaleImputationEntity();
                    ie.setVentaRapida(entity);
                    ie.setProductoId(imp.productoId());
                    ie.setCantidad(imp.cantidad());
                    ie.setMontoImputado(imp.montoImputado());
                    ie.setCostoUnitarioHistorico(imp.costoUnitarioHistorico());
                    ie.setCreatedAt(imp.createdAt());
                    entity.getImputaciones().add(ie);
                }
            }
        }

        return toQuickSaleDomain(quickSaleRepository.saveAndFlush(entity));
    }

    @Override
    public long countPendingByCompanyId(Long companyId) {
        return quickSaleRepository.countPendingByCompanyId(companyId);
    }

    @Override
    public SaleReturn save(SaleReturn saleReturn) {
        SaleReturnEntity entity = new SaleReturnEntity();
        entity.setVentaId(saleReturn.ventaId());
        entity.setTurnoId(saleReturn.turnoId());
        entity.setUserId(saleReturn.userId());
        entity.setMotivoDevolucionConfigId(saleReturn.motivoDevolucionConfigId());
        entity.setMetodoReintegroConfigId(saleReturn.metodoReintegroConfigId());
        entity.setReintegroStock(saleReturn.reintegroStock());
        entity.setMontoDevuelto(saleReturn.montoDevuelto());
        entity.setObservaciones(saleReturn.observaciones());
        entity.setFecha(saleReturn.fecha());

        for (SaleReturnItem item : saleReturn.items()) {
            SaleReturnDetailEntity de = new SaleReturnDetailEntity();
            de.setDevolucion(entity);
            de.setDetalleVentaId(item.detalleVentaId());
            de.setProductoId(item.productoId());
            de.setCantidad(item.cantidad());
            de.setMontoReintegro(item.montoReintegro());
            entity.getDetalles().add(de);
        }

        return toReturnDomain(saleReturnRepository.saveAndFlush(entity));
    }

    @Override
    public List<SaleReturn> findByVentaIdOrderByFechaDesc(Long ventaId) {
        return saleReturnRepository.findAllByVentaIdOrderByFechaDesc(ventaId).stream()
                .map(this::toReturnDomain)
                .toList();
    }

    @Override
    public Map<Long, BigDecimal> sumReturnedQuantitiesByVentaId(Long ventaId) {
        Map<Long, BigDecimal> map = new HashMap<>();
        for (SaleReturnEntity ret : saleReturnRepository.findAllByVentaIdOrderByFechaDesc(ventaId)) {
            for (SaleReturnDetailEntity det : ret.getDetalles()) {
                map.merge(det.getDetalleVentaId(), det.getCantidad(), BigDecimal::add);
            }
        }
        return map;
    }

    private record SaleMetadata(
            Long jornadaId,
            Long empleadoId,
            String empleadoNombre,
            String clienteNombre
    ) {}

    private Map<Long, SaleMetadata> loadMetadataBySaleIds(List<Long> ventaIds) {
        if (ventaIds == null || ventaIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, SaleMetadata> map = new HashMap<>();
        jdbc.query("""
                SELECT v.id AS venta_id,
                       t.jornada_id,
                       t.empleado_id,
                       COALESCE(e.nombre, u.nombre, 'Operador') AS empleado_nombre,
                       c.nombre AS cliente_nombre
                FROM ventas v
                JOIN turnos t ON t.id = v.turno_id
                LEFT JOIN empleados e ON e.id = t.empleado_id
                LEFT JOIN usuarios u ON u.id = v.user_id
                LEFT JOIN clientes c ON c.id = v.cliente_id AND c.company_id = v.company_id
                WHERE v.id IN (:ventaIds)
                """,
                new MapSqlParameterSource("ventaIds", ventaIds),
                rs -> {
                    Long ventaId = rs.getLong("venta_id");
                    Long jornadaId = rs.getObject("jornada_id") != null ? rs.getLong("jornada_id") : null;
                    Long empleadoId = rs.getObject("empleado_id") != null ? rs.getLong("empleado_id") : null;
                    map.put(ventaId, new SaleMetadata(
                            jornadaId,
                            empleadoId,
                            rs.getString("empleado_nombre"),
                            rs.getString("cliente_nombre")
                    ));
                });
        return map;
    }

    private Sale toSaleDomain(SaleEntity e) {
        return toSaleDomain(e, null);
    }

    private Sale toSaleDomain(SaleEntity e, SaleMetadata metadata) {
        Long companyId = e.getCompanyId();
        List<SaleItem> items = e.getDetalles().stream()
                .map(d -> {
                    String prodName = null;
                    if (d.getProductoId() != null) {
                        try {
                            prodName = posInventoryPort.requireProductSnapshot(d.getProductoId(), companyId).nombre();
                        } catch (Exception ignored) {
                            prodName = "Producto #" + d.getProductoId();
                        }
                    }
                    return new SaleItem(
                            d.getId(),
                            e.getId(),
                            d.getProductoId(),
                            prodName,
                            d.getDescripcionManual(),
                            d.isEsRapido(),
                            d.getNroLista(),
                            d.getCantidad(),
                            d.getPrecioUnitarioAplicado(),
                            d.getDescuento(),
                            d.getCostoUnitarioHistorico(),
                            d.getSubtotal()
                    );
                })
                .toList();

        List<SalePayment> pagos = e.getPagos().stream()
                .map(p -> {
                    var summary = configLookupPort.findDetailSummaryById(p.getMetodoPagoConfigId()).orElse(null);
                    return new SalePayment(
                            p.getId(),
                            e.getId(),
                            p.getMetodoPagoConfigId(),
                            summary != null ? summary.code() : null,
                            summary != null ? summary.name() : "Método #" + p.getMetodoPagoConfigId(),
                            p.getMonto()
                    );
                })
                .toList();

        return new Sale(
                e.getId(),
                e.getCompanyId(),
                e.getTurnoId(),
                e.getUserId(),
                e.getClienteId(),
                e.getNroComprobante(),
                e.getTotal(),
                Sale.SaleStatus.valueOf(e.getEstado()),
                e.getFecha(),
                items,
                pagos,
                metadata != null ? metadata.empleadoId() : null,
                metadata != null ? metadata.empleadoNombre() : null,
                metadata != null ? metadata.clienteNombre() : null,
                metadata != null ? metadata.jornadaId() : null
        );
    }

    private Map<Long, List<QuickSalePending.PaymentMethodSummary>> loadPaymentMethodsBySaleIds(List<Long> ventaIds) {
        if (ventaIds == null || ventaIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, List<QuickSalePending.PaymentMethodSummary>> map = new HashMap<>();
        jdbc.query("""
                SELECT pv.venta_id,
                       cd.code AS metodo_codigo,
                       cd.name AS metodo_nombre,
                       pv.monto
                FROM pagos_venta pv
                JOIN configuracion_detalle cd ON cd.id = pv.metodo_pago_config_id
                WHERE pv.venta_id IN (:ventaIds)
                ORDER BY pv.venta_id ASC, pv.id ASC
                """,
                new MapSqlParameterSource("ventaIds", ventaIds),
                rs -> {
                    Long ventaId = rs.getLong("venta_id");
                    BigDecimal rawMonto = rs.getBigDecimal("monto");
                    BigDecimal monto = rawMonto != null
                            ? rawMonto.setScale(4, RoundingMode.HALF_UP)
                            : BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
                    map.computeIfAbsent(ventaId, k -> new ArrayList<>())
                            .add(new QuickSalePending.PaymentMethodSummary(
                                    rs.getString("metodo_codigo"),
                                    rs.getString("metodo_nombre"),
                                    monto
                            ));
                });
        return map;
    }

    private QuickSalePending toQuickSaleDomain(QuickSalePendingEntity e) {
        Long ventaId = e.getDetalleVenta().getVenta().getId();
        List<QuickSalePending.PaymentMethodSummary> mediosPago =
                loadPaymentMethodsBySaleIds(List.of(ventaId)).getOrDefault(ventaId, List.of());
        return toQuickSaleDomain(e, mediosPago);
    }

    private QuickSalePending toQuickSaleDomain(
            QuickSalePendingEntity e,
            List<QuickSalePending.PaymentMethodSummary> mediosPago
    ) {
        SaleDetailEntity dv = e.getDetalleVenta();
        SaleEntity v = dv.getVenta();
        Long companyId = v.getCompanyId();

        List<QuickSaleImputation> imps = e.getImputaciones().stream()
                .map(imp -> {
                    String prodName;
                    try {
                        prodName = posInventoryPort.requireProductSnapshot(imp.getProductoId(), companyId).nombre();
                    } catch (Exception ex) {
                        prodName = "Producto #" + imp.getProductoId();
                    }
                    return new QuickSaleImputation(
                            imp.getId(),
                            e.getId(),
                            imp.getProductoId(),
                            prodName,
                            imp.getCantidad(),
                            imp.getMontoImputado(),
                            imp.getCostoUnitarioHistorico(),
                            imp.getCreatedAt()
                    );
                })
                .toList();

        return new QuickSalePending(
                e.getId(),
                dv.getId(),
                v.getId(),
                companyId,
                v.getFecha(),
                dv.getDescripcionManual(),
                e.getMontoOriginal(),
                e.getSaldoPendiente(),
                QuickSalePending.QuickSaleStatus.valueOf(e.getEstado()),
                e.getConciliadoPorUserId(),
                e.getConciliadoAt(),
                imps,
                mediosPago
        );
    }

    private SaleReturn toReturnDomain(SaleReturnEntity e) {
        var motivo = configLookupPort.findDetailSummaryById(e.getMotivoDevolucionConfigId()).orElse(null);
        var metodo = configLookupPort.findDetailSummaryById(e.getMetodoReintegroConfigId()).orElse(null);

        List<SaleReturnItem> items = e.getDetalles().stream()
                .map(d -> new SaleReturnItem(
                        d.getId(),
                        e.getId(),
                        d.getDetalleVentaId(),
                        d.getProductoId(),
                        d.getCantidad(),
                        d.getMontoReintegro()
                ))
                .toList();

        return new SaleReturn(
                e.getId(),
                e.getVentaId(),
                e.getTurnoId(),
                e.getUserId(),
                e.getMotivoDevolucionConfigId(),
                motivo != null ? motivo.name() : null,
                e.getMetodoReintegroConfigId(),
                metodo != null ? metodo.code() : null,
                metodo != null ? metodo.name() : null,
                e.isReintegroStock(),
                e.getMontoDevuelto(),
                e.getObservaciones(),
                e.getFecha(),
                items
        );
    }
}
