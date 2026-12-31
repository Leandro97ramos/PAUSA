package com.pausa.api.sales.infrastructure.adapter.in.web;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.pausa.api.sales.domain.exception.SaleValidationException;
import com.pausa.api.sales.domain.model.*;
import com.pausa.api.sales.domain.port.in.ProcessSaleUseCase;
import com.pausa.api.sales.domain.port.in.ReconcileQuickSaleUseCase;
import com.pausa.api.sales.domain.port.in.ReturnSaleUseCase;
import com.pausa.api.sales.domain.port.in.SalesQueryUseCase;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/ventas")
public class SaleController {

    private final ProcessSaleUseCase processSaleUseCase;
    private final SalesQueryUseCase salesQueryUseCase;
    private final ReconcileQuickSaleUseCase reconcileQuickSaleUseCase;
    private final ReturnSaleUseCase returnSaleUseCase;

    public SaleController(
            ProcessSaleUseCase processSaleUseCase,
            SalesQueryUseCase salesQueryUseCase,
            ReconcileQuickSaleUseCase reconcileQuickSaleUseCase,
            ReturnSaleUseCase returnSaleUseCase
    ) {
        this.processSaleUseCase = processSaleUseCase;
        this.salesQueryUseCase = salesQueryUseCase;
        this.reconcileQuickSaleUseCase = reconcileQuickSaleUseCase;
        this.returnSaleUseCase = returnSaleUseCase;
    }

    // --- Request DTOs ---

    public record SaleItemRequest(
            Long producto_id,
            @Size(max = 255) String descripcion,
            boolean es_rapido,
            @Min(1) @Max(5) Integer nro_lista,
            @NotNull @DecimalMin("0.0001") BigDecimal cantidad,
            @NotNull @DecimalMin("0.00") BigDecimal precio_unitario,
            @DecimalMin("0.00") BigDecimal descuento
    ) {
    }

    public record SalePaymentRequest(
            @NotNull Long metodo_pago_config_id,
            @NotNull @DecimalMin("0.01") BigDecimal monto
    ) {
    }

    public record CreateSaleRequest(
            Long cliente_id,
            @Size(max = 50) String nro_comprobante,
            @Min(1) @Max(5) Integer nro_lista,
            @NotEmpty @Valid List<SaleItemRequest> items,
            @NotEmpty @Valid List<SalePaymentRequest> pagos
    ) {
    }

    public record ImputationRequest(
            @NotNull Long producto_id,
            @NotNull @DecimalMin("0.0001") BigDecimal cantidad,
            @NotNull @DecimalMin("0.01") BigDecimal monto_imputado
    ) {
    }

    public record ReconcileQuickSaleRequest(
            @NotNull ReconcileQuickSaleUseCase.ReconcileAction accion,
            @Valid List<ImputationRequest> imputaciones
    ) {
    }

    public record ReturnItemRequest(
            @NotNull Long detalle_venta_id,
            @NotNull @DecimalMin("0.0001") BigDecimal cantidad,
            @NotNull @DecimalMin("0.01") BigDecimal monto_reintegro
    ) {
    }

    public record CreateReturnRequest(
            @NotNull Long motivo_devolucion_config_id,
            @NotNull Long metodo_reintegro_config_id,
            boolean reintegrar_stock,
            String observaciones,
            @NotEmpty @Valid List<ReturnItemRequest> items_devueltos,
            @JsonAlias("clienteId") Long cliente_id
    ) {
    }

    // --- Response DTOs ---

    public record SaleItemResponse(
            Long id,
            Long producto_id,
            String nombre,
            boolean es_rapido,
            int nro_lista,
            BigDecimal cantidad,
            BigDecimal precio_unitario_aplicado,
            BigDecimal descuento,
            BigDecimal costo_unitario_historico,
            BigDecimal subtotal,
            BigDecimal cantidad_devuelta
    ) {
        static SaleItemResponse from(SaleItem item, BigDecimal devuelta) {
            return new SaleItemResponse(
                    item.id(),
                    item.productoId(),
                    item.esRapido() ? item.descripcionManual() : item.productoNombre(),
                    item.esRapido(),
                    item.nroLista(),
                    item.cantidad(),
                    item.precioUnitarioAplicado(),
                    item.descuento(),
                    item.costoUnitarioHistorico(),
                    item.subtotal(),
                    devuelta != null ? devuelta : BigDecimal.ZERO
            );
        }
    }

    public record SalePaymentResponse(
            Long id,
            Long metodo_pago_config_id,
            String metodo_codigo,
            String metodo_nombre,
            BigDecimal monto
    ) {
        static SalePaymentResponse from(SalePayment p) {
            return new SalePaymentResponse(
                    p.id(),
                    p.metodoPagoConfigId(),
                    p.metodoPagoCode(),
                    p.metodoPagoNombre(),
                    p.monto()
            );
        }
    }

    public record SaleReturnResponse(
            Long id,
            Long venta_id,
            Long turno_id,
            Long motivo_devolucion_config_id,
            String motivo_nombre,
            Long metodo_reintegro_config_id,
            String metodo_reintegro_codigo,
            String metodo_reintegro_nombre,
            boolean reintegro_stock,
            BigDecimal monto_devuelto,
            String observaciones,
            Instant fecha
    ) {
        static SaleReturnResponse from(SaleReturn r) {
            return new SaleReturnResponse(
                    r.id(),
                    r.ventaId(),
                    r.turnoId(),
                    r.motivoDevolucionConfigId(),
                    r.motivoNombre(),
                    r.metodoReintegroConfigId(),
                    r.metodoReintegroCode(),
                    r.metodoReintegroNombre(),
                    r.reintegroStock(),
                    r.montoDevuelto(),
                    r.observaciones(),
                    r.fecha()
            );
        }
    }

    public record SaleResponse(
            Long id,
            Long turno_id,
            Long jornada_id,
            Long user_id,
            Long empleado_id,
            String empleado_nombre,
            Long cliente_id,
            String cliente_nombre,
            String nro_comprobante,
            BigDecimal total,
            String estado,
            Instant fecha,
            boolean tiene_f10,
            List<SaleItemResponse> items,
            List<SalePaymentResponse> pagos,
            List<SaleReturnResponse> devoluciones
    ) {
        static SaleResponse from(Sale s, List<SaleReturn> devoluciones, Map<Long, BigDecimal> returnedMap) {
            boolean tieneF10 = s.items().stream().anyMatch(SaleItem::esRapido);
            return new SaleResponse(
                    s.id(),
                    s.turnoId(),
                    s.jornadaId(),
                    s.userId(),
                    s.empleadoId(),
                    s.empleadoNombre(),
                    s.clienteId(),
                    s.clienteNombre(),
                    s.nroComprobante(),
                    s.total(),
                    s.estado().name(),
                    s.fecha(),
                    tieneF10,
                    s.items().stream()
                            .map(i -> SaleItemResponse.from(i, returnedMap.get(i.id())))
                            .toList(),
                    s.pagos().stream().map(SalePaymentResponse::from).toList(),
                    devoluciones.stream().map(SaleReturnResponse::from).toList()
            );
        }
    }

    public record CreateSaleConfirmationResponse(
            SaleResponse venta,
            BigDecimal vuelto,
            List<String> alertas_stock
    ) {
    }

    public record PagedSalesResponse(
            List<SaleResponse> items,
            int page,
            int size,
            long totalElements,
            int totalPages,
            BigDecimal totalMonto
    ) {
    }

    public record QuickSaleImputationResponse(
            Long id,
            Long producto_id,
            String producto_nombre,
            BigDecimal cantidad,
            BigDecimal monto_imputado,
            BigDecimal costo_unitario_historico,
            Instant created_at
    ) {
        static QuickSaleImputationResponse from(QuickSaleImputation imp) {
            return new QuickSaleImputationResponse(
                    imp.id(),
                    imp.productoId(),
                    imp.productoNombre(),
                    imp.cantidad(),
                    imp.montoImputado(),
                    imp.costoUnitarioHistorico(),
                    imp.createdAt()
            );
        }
    }

    public record QuickSalePaymentMethodResponse(
            String codigo,
            String metodo,
            BigDecimal monto
    ) {
        static QuickSalePaymentMethodResponse from(QuickSalePending.PaymentMethodSummary p) {
            return new QuickSalePaymentMethodResponse(p.codigo(), p.metodo(), p.monto());
        }
    }

    public record QuickSalePendingResponse(
            Long id,
            Long detalle_venta_id,
            Long venta_id,
            Instant fecha_venta,
            String descripcion_manual,
            BigDecimal monto_original,
            BigDecimal saldo_pendiente,
            String estado,
            Long conciliado_por_user_id,
            Instant conciliado_at,
            List<QuickSaleImputationResponse> imputaciones,
            List<QuickSalePaymentMethodResponse> medios_pago
    ) {
        static QuickSalePendingResponse from(QuickSalePending q) {
            return new QuickSalePendingResponse(
                    q.id(),
                    q.detalleVentaId(),
                    q.ventaId(),
                    q.fechaVenta(),
                    q.descripcionManual(),
                    q.montoOriginal(),
                    q.saldoPendiente(),
                    q.estado().name(),
                    q.conciliadoPorUserId(),
                    q.conciliadoAt(),
                    q.imputaciones() != null
                            ? q.imputaciones().stream().map(QuickSaleImputationResponse::from).toList()
                            : List.of(),
                    q.mediosPago() != null
                            ? q.mediosPago().stream().map(QuickSalePaymentMethodResponse::from).toList()
                            : List.of()
            );
        }
    }

    public record ReconcileQuickSaleResponse(
            QuickSalePendingResponse venta_rapida,
            List<String> alertas_stock
    ) {
    }

    // --- Endpoints ---

    @PostMapping
    public ResponseEntity<CreateSaleConfirmationResponse> createSale(
            @Valid @RequestBody CreateSaleRequest request
    ) {
        var result = processSaleUseCase.processSale(new ProcessSaleUseCase.ProcessSaleCommand(
                request.cliente_id(),
                request.nro_comprobante(),
                request.nro_lista() != null ? request.nro_lista() : 1,
                request.items().stream()
                        .map(i -> new ProcessSaleUseCase.SaleItemInput(
                                i.producto_id(),
                                i.descripcion(),
                                i.es_rapido(),
                                i.nro_lista(),
                                i.cantidad(),
                                i.precio_unitario(),
                                i.descuento()
                        ))
                        .toList(),
                request.pagos().stream()
                        .map(p -> new ProcessSaleUseCase.SalePaymentInput(
                                p.metodo_pago_config_id(),
                                p.monto()
                        ))
                        .toList()
        ));

        return ResponseEntity.status(HttpStatus.CREATED).body(new CreateSaleConfirmationResponse(
                SaleResponse.from(result.sale(), List.of(), Map.of()),
                result.vuelto(),
                result.alertasStock()
        ));
    }

    @GetMapping
    public ResponseEntity<PagedSalesResponse> listSales(
            @RequestParam(defaultValue = "true") boolean soloTurnoActual,
            @RequestParam(required = false) Long turnoId,
            @RequestParam(required = false) Long jornadaId,
            @RequestParam(required = false) Long empleadoId,
            @RequestParam(required = false) Long metodoPagoId,
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Boolean conDevolucion,
            @RequestParam(required = false) Boolean conF10,
            @RequestParam(required = false) String desde,
            @RequestParam(required = false) String hasta,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        var paged = salesQueryUseCase.listSales(
                new SalesQueryUseCase.SaleSearchFilter(
                        soloTurnoActual,
                        turnoId,
                        jornadaId,
                        empleadoId,
                        metodoPagoId,
                        estado,
                        q,
                        conDevolucion,
                        conF10,
                        parseBoundaryInstant(desde, false),
                        parseBoundaryInstant(hasta, true)
                ),
                page,
                size
        );
        return ResponseEntity.ok(new PagedSalesResponse(
                paged.items().stream().map(s -> SaleResponse.from(s, List.of(), Map.of())).toList(),
                paged.page(),
                paged.size(),
                paged.totalElements(),
                paged.totalPages(),
                paged.totalMonto()
        ));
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
            throw new SaleValidationException("POS_INVALID_DATE_FORMAT", "Formato de fecha inválido: " + trimmed);
        }
    }

    @GetMapping("/{id}")
    public ResponseEntity<SaleResponse> getSaleDetail(@PathVariable Long id) {
        var detail = salesQueryUseCase.getSaleDetail(id);
        return ResponseEntity.ok(SaleResponse.from(
                detail.sale(),
                detail.devoluciones(),
                detail.cantidadesDevueltasPorDetalle()
        ));
    }

    @GetMapping("/rapidas")
    public ResponseEntity<List<QuickSalePendingResponse>> listQuickSales(
            @RequestParam(required = false) String estado
    ) {
        List<QuickSalePendingResponse> list = reconcileQuickSaleUseCase.listQuickSales(estado).stream()
                .map(QuickSalePendingResponse::from)
                .toList();
        return ResponseEntity.ok(list);
    }

    @PostMapping("/rapidas/{id}/conciliar")
    public ResponseEntity<ReconcileQuickSaleResponse> reconcileQuickSale(
            @PathVariable Long id,
            @Valid @RequestBody ReconcileQuickSaleRequest request
    ) {
        var result = reconcileQuickSaleUseCase.reconcile(
                id,
                new ReconcileQuickSaleUseCase.ReconcileCommand(
                        request.accion(),
                        request.imputaciones() != null
                                ? request.imputaciones().stream()
                                .map(imp -> new ReconcileQuickSaleUseCase.ImputationInput(
                                        imp.producto_id(), imp.cantidad(), imp.monto_imputado()))
                                .toList()
                                : List.of()
                )
        );
        return ResponseEntity.ok(new ReconcileQuickSaleResponse(
                QuickSalePendingResponse.from(result.quickSale()),
                result.alertasStock()
        ));
    }

    @PostMapping("/{id}/devolucion")
    public ResponseEntity<SaleResponse> registerReturn(
            @PathVariable Long id,
            @Valid @RequestBody CreateReturnRequest request
    ) {
        returnSaleUseCase.registerReturn(
                id,
                new ReturnSaleUseCase.RegisterReturnCommand(
                        request.motivo_devolucion_config_id(),
                        request.metodo_reintegro_config_id(),
                        request.reintegrar_stock(),
                        request.observaciones(),
                        request.items_devueltos().stream()
                                .map(i -> new ReturnSaleUseCase.ReturnItemInput(
                                        i.detalle_venta_id(), i.cantidad(), i.monto_reintegro()))
                                .toList(),
                        request.cliente_id()
                )
        );
        var fullDetail = salesQueryUseCase.getSaleDetail(id);
        return ResponseEntity.ok(SaleResponse.from(
                fullDetail.sale(),
                fullDetail.devoluciones(),
                fullDetail.cantidadesDevueltasPorDetalle()
        ));
    }
}
