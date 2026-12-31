package com.pausa.api.reports.infrastructure.adapter.in.web;

import com.pausa.api.reports.domain.model.SalesSummaryReport;
import com.pausa.api.reports.domain.model.StockValuationReport;
import com.pausa.api.reports.domain.model.TopProductRankingItem;
import com.pausa.api.reports.domain.port.in.ReportsQueryUseCase;
import com.pausa.api.shared.domain.exception.DomainException;
import com.pausa.api.subscriptions.infrastructure.adapter.in.web.RequiresFeature;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * Controlador REST de solo lectura para Inteligencia de Negocio y Reportes (Módulo 01.6).
 * RN-REP-02: Restringido exclusivamente al rol ADMIN.
 */
@RestController
@RequestMapping("/api/v1/reportes")
@PreAuthorize("hasRole('ADMIN')")
@RequiresFeature("reportes_bi")
public class ReportController {

    private final ReportsQueryUseCase reportsQueryUseCase;

    public ReportController(ReportsQueryUseCase reportsQueryUseCase) {
        this.reportsQueryUseCase = reportsQueryUseCase;
    }

    public record SalesKpisResponse(
            BigDecimal total_ventas_netas,
            BigDecimal costo_mercaderia,
            BigDecimal ganancia_bruta,
            BigDecimal margen_promedio_porcentaje,
            BigDecimal ticket_promedio,
            long cantidad_operaciones
    ) {
        static SalesKpisResponse from(SalesSummaryReport.SalesKpis k) {
            return new SalesKpisResponse(
                    k.totalVentasNetas(),
                    k.costoMercaderia(),
                    k.gananciaBruta(),
                    k.margenPromedioPorcentaje(),
                    k.ticketPromedio(),
                    k.cantidadOperaciones()
            );
        }
    }

    public record DailySalesPointResponse(
            String fecha,
            BigDecimal ventas_netas,
            BigDecimal costo_mercaderia,
            BigDecimal ganancia_bruta,
            long cantidad_operaciones
    ) {
        static DailySalesPointResponse from(SalesSummaryReport.DailySalesPoint p) {
            return new DailySalesPointResponse(
                    p.fecha().toString(),
                    p.ventasNetas(),
                    p.costoMercaderia(),
                    p.gananciaBruta(),
                    p.cantidadOperaciones()
            );
        }
    }

    public record PaymentMethodBreakdownResponse(
            Long metodo_pago_config_id,
            String codigo,
            String nombre,
            BigDecimal total_recaudado,
            long cantidad_operaciones,
            BigDecimal porcentaje
    ) {
        static PaymentMethodBreakdownResponse from(SalesSummaryReport.PaymentMethodBreakdown m) {
            return new PaymentMethodBreakdownResponse(
                    m.metodoPagoConfigId(),
                    m.codigo(),
                    m.nombre(),
                    m.totalRecaudado(),
                    m.cantidadOperaciones(),
                    m.porcentaje()
            );
        }
    }

    public record SalesSummaryResponse(
            Instant desde,
            Instant hasta,
            Long turno_id,
            Long user_id,
            SalesKpisResponse kpis,
            List<DailySalesPointResponse> serie_diaria,
            List<PaymentMethodBreakdownResponse> medios_pago
    ) {
        static SalesSummaryResponse from(SalesSummaryReport r) {
            return new SalesSummaryResponse(
                    r.desde(),
                    r.hasta(),
                    r.turnoId(),
                    r.userId(),
                    SalesKpisResponse.from(r.kpis()),
                    r.serieDiaria().stream().map(DailySalesPointResponse::from).toList(),
                    r.mediosPago().stream().map(PaymentMethodBreakdownResponse::from).toList()
            );
        }
    }

    public record CriticalStockItemResponse(
            Long producto_id,
            String codigo_barras,
            String nombre,
            BigDecimal stock_actual,
            BigDecimal stock_minimo,
            BigDecimal stock_ideal,
            BigDecimal precio_costo
    ) {
        static CriticalStockItemResponse from(StockValuationReport.CriticalStockItem i) {
            return new CriticalStockItemResponse(
                    i.productoId(),
                    i.codigoBarras(),
                    i.nombre(),
                    i.stockActual(),
                    i.stockMinimo(),
                    i.stockIdeal(),
                    i.precioCosto()
            );
        }
    }

    public record StockValuationResponse(
            BigDecimal capital_a_costo,
            BigDecimal valor_venta_lista_1,
            BigDecimal ganancia_potencial_stock,
            long total_productos_activos,
            long productos_stock_bajo,
            long productos_sin_stock,
            long productos_stock_negativo,
            long productos_criticos_total,
            List<CriticalStockItemResponse> top_stock_critico
    ) {
        static StockValuationResponse from(StockValuationReport r) {
            return new StockValuationResponse(
                    r.capitalACosto(),
                    r.valorVentaLista1(),
                    r.gananciaPotencialStock(),
                    r.totalProductosActivos(),
                    r.productosStockBajo(),
                    r.productosSinStock(),
                    r.productosStockNegativo(),
                    r.productosCriticosTotal(),
                    r.topStockCritico().stream().map(CriticalStockItemResponse::from).toList()
            );
        }
    }

    public record TopProductRankingResponse(
            Long producto_id,
            String codigo_barras,
            String nombre,
            String categoria_nombre,
            BigDecimal unidades_vendidas,
            BigDecimal ingresos_netos,
            BigDecimal costo_historico_total,
            BigDecimal ganancia_bruta,
            BigDecimal margen_porcentaje
    ) {
        static TopProductRankingResponse from(TopProductRankingItem item) {
            return new TopProductRankingResponse(
                    item.productoId(),
                    item.codigoBarras(),
                    item.nombre(),
                    item.categoriaNombre(),
                    item.unidadesVendidas(),
                    item.ingresosNetos(),
                    item.costoHistoricoTotal(),
                    item.gananciaBruta(),
                    item.margenPorcentaje()
            );
        }
    }

    @GetMapping("/resumen")
    public ResponseEntity<SalesSummaryResponse> getSalesSummary(
            @RequestParam(required = false) String desde,
            @RequestParam(required = false) String hasta,
            @RequestParam(required = false) Long turnoId,
            @RequestParam(required = false) Long userId
    ) {
        var report = reportsQueryUseCase.getSalesSummary(new ReportsQueryUseCase.ReportDateFilter(
                parseBoundaryInstant(desde, false),
                parseBoundaryInstant(hasta, true),
                turnoId,
                userId
        ));
        return ResponseEntity.ok(SalesSummaryResponse.from(report));
    }

    @GetMapping("/valorizacion-stock")
    public ResponseEntity<StockValuationResponse> getStockValuation() {
        return ResponseEntity.ok(StockValuationResponse.from(reportsQueryUseCase.getStockValuation()));
    }

    @GetMapping("/ranking-productos")
    public ResponseEntity<List<TopProductRankingResponse>> getTopProducts(
            @RequestParam(required = false) String desde,
            @RequestParam(required = false) String hasta,
            @RequestParam(required = false) Long turnoId,
            @RequestParam(required = false) Long userId,
            @RequestParam(defaultValue = "10") int limite
    ) {
        List<TopProductRankingResponse> ranking = reportsQueryUseCase.getTopProducts(
                        new ReportsQueryUseCase.ReportDateFilter(
                                parseBoundaryInstant(desde, false),
                                parseBoundaryInstant(hasta, true),
                                turnoId,
                                userId
                        ),
                        limite
                )
                .stream()
                .map(TopProductRankingResponse::from)
                .toList();
        return ResponseEntity.ok(ranking);
    }

    @GetMapping("/medios-pago")
    public ResponseEntity<List<PaymentMethodBreakdownResponse>> getPaymentMethods(
            @RequestParam(required = false) String desde,
            @RequestParam(required = false) String hasta,
            @RequestParam(required = false) Long turnoId,
            @RequestParam(required = false) Long userId
    ) {
        List<PaymentMethodBreakdownResponse> breakdown = reportsQueryUseCase.getPaymentMethodsBreakdown(
                        new ReportsQueryUseCase.ReportDateFilter(
                                parseBoundaryInstant(desde, false),
                                parseBoundaryInstant(hasta, true),
                                turnoId,
                                userId
                        )
                )
                .stream()
                .map(PaymentMethodBreakdownResponse::from)
                .toList();
        return ResponseEntity.ok(breakdown);
    }

    private static Instant parseBoundaryInstant(String raw, boolean endOfDay) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        try {
            if (trimmed.length() == 10) {
                LocalDate date = LocalDate.parse(trimmed);
                return endOfDay
                        ? date.atTime(LocalTime.of(23, 59, 59, 999_000_000)).toInstant(ZoneOffset.UTC)
                        : date.atStartOfDay().toInstant(ZoneOffset.UTC);
            }
            return Instant.parse(trimmed);
        } catch (DateTimeParseException ex) {
            throw new DomainException("REP_INVALID_DATE_FORMAT", "Formato de fecha inválido: " + trimmed) {};
        }
    }
}
