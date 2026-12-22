package com.pausa.api.sales.infrastructure.adapter.out.persistence;

import com.pausa.api.config.domain.port.out.ConfigLookupPort;
import com.pausa.api.inventory.domain.port.out.PosInventoryPort;
import com.pausa.api.sales.domain.model.*;
import com.pausa.api.sales.domain.port.in.SalesQueryUseCase;
import com.pausa.api.sales.domain.port.out.QuickSaleRepositoryPort;
import com.pausa.api.sales.domain.port.out.SaleRepositoryPort;
import com.pausa.api.sales.domain.port.out.SaleReturnRepositoryPort;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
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

    public SalePersistenceAdapter(
            SaleJpaRepository saleRepository,
            SaleDetailJpaRepository saleDetailRepository,
            QuickSalePendingJpaRepository quickSaleRepository,
            SaleReturnJpaRepository saleReturnRepository,
            ConfigLookupPort configLookupPort,
            PosInventoryPort posInventoryPort
    ) {
        this.saleRepository = saleRepository;
        this.saleDetailRepository = saleDetailRepository;
        this.quickSaleRepository = quickSaleRepository;
        this.saleReturnRepository = saleReturnRepository;
        this.configLookupPort = configLookupPort;
        this.posInventoryPort = posInventoryPort;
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
        return saleRepository.findByIdAndCompanyId(saleId, companyId).map(this::toSaleDomain);
    }

    @Override
    public SalesQueryUseCase.PagedSales search(
            Long companyId,
            Long turnoId,
            String estado,
            Instant desde,
            Instant hasta,
            int page,
            int size
    ) {
        boolean filterTurno = turnoId != null;
        Long safeTurnoId = filterTurno ? turnoId : -1L;
        boolean filterEstado = estado != null && !estado.isBlank();
        String safeEstado = filterEstado ? estado.trim().toUpperCase(Locale.ROOT) : "";
        boolean filterDesde = desde != null;
        Instant safeDesde = filterDesde ? desde : Instant.EPOCH;
        boolean filterHasta = hasta != null;
        Instant safeHasta = filterHasta ? hasta : Instant.EPOCH;

        Page<SaleEntity> result = saleRepository.search(
                companyId,
                filterTurno,
                safeTurnoId,
                filterEstado,
                safeEstado,
                filterDesde,
                safeDesde,
                filterHasta,
                safeHasta,
                PageRequest.of(page, size)
        );
        return new SalesQueryUseCase.PagedSales(
                result.getContent().stream().map(this::toSaleDomain).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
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
        return quickSaleRepository.findByCompanyAndOptionalStatus(companyId, filterEstado, safeEstado).stream()
                .map(this::toQuickSaleDomain)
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

    private Sale toSaleDomain(SaleEntity e) {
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
                pagos
        );
    }

    private QuickSalePending toQuickSaleDomain(QuickSalePendingEntity e) {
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
                imps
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
