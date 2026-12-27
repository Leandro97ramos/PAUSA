package com.pausa.api.inventory.infrastructure.adapter.in.web;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.pausa.api.inventory.domain.model.PriceHistoryEntry;
import com.pausa.api.inventory.domain.model.Product;
import com.pausa.api.inventory.domain.model.ProductPrice;
import com.pausa.api.inventory.domain.model.RoundingRule;
import com.pausa.api.inventory.domain.port.in.BulkPriceUpdateUseCase;
import com.pausa.api.inventory.domain.port.in.GetPriceHistoryQuery;
import com.pausa.api.inventory.domain.port.in.ImportProductsCsvUseCase;
import com.pausa.api.inventory.domain.port.in.ManageProductUseCase;
import com.pausa.api.inventory.domain.port.in.RestockProductsUseCase;
import com.pausa.api.inventory.domain.port.in.SearchProductsQuery;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1/products")
public class ProductController {

    private final ManageProductUseCase manageProductUseCase;
    private final SearchProductsQuery searchProductsQuery;
    private final BulkPriceUpdateUseCase bulkPriceUpdateUseCase;
    private final RestockProductsUseCase restockProductsUseCase;
    private final GetPriceHistoryQuery getPriceHistoryQuery;
    private final ImportProductsCsvUseCase importProductsCsvUseCase;

    public ProductController(
            ManageProductUseCase manageProductUseCase,
            SearchProductsQuery searchProductsQuery,
            BulkPriceUpdateUseCase bulkPriceUpdateUseCase,
            RestockProductsUseCase restockProductsUseCase,
            GetPriceHistoryQuery getPriceHistoryQuery,
            ImportProductsCsvUseCase importProductsCsvUseCase
    ) {
        this.manageProductUseCase = manageProductUseCase;
        this.searchProductsQuery = searchProductsQuery;
        this.bulkPriceUpdateUseCase = bulkPriceUpdateUseCase;
        this.restockProductsUseCase = restockProductsUseCase;
        this.getPriceHistoryQuery = getPriceHistoryQuery;
        this.importProductsCsvUseCase = importProductsCsvUseCase;
    }

    public record IdentityDto(
            @Size(max = 50) String codigo_barras,
            @NotBlank @Size(max = 255) String nombre,
            String descripcion,
            @NotNull Long marca_config_id,
            @NotNull Long categoria_config_id,
            @NotNull Long unidad_config_id,
            @Size(max = 255) String imagen_url
    ) {
    }

    public record RoundingDto(
            RoundingRule.RoundingDirection direccion,
            RoundingRule.RoundingUnit unidad,
            Integer multiplo,
            String codigo
    ) {
        RoundingRule toDomain() {
            if (codigo != null && !codigo.isBlank() && direccion == null && multiplo == null) {
                return RoundingRule.fromCode(codigo);
            }
            if (direccion == null) {
                return RoundingRule.none();
            }
            if (direccion == RoundingRule.RoundingDirection.NINGUNO) {
                return RoundingRule.none();
            }
            if (multiplo != null && multiplo > 0) {
                return new RoundingRule(direccion, unidad, multiplo, codigo);
            }
            if (unidad == null) {
                return RoundingRule.none();
            }
            return new RoundingRule(direccion, unidad);
        }
    }

    public record PriceListDto(
            @Min(1) @Max(5) int nro_lista,
            BigDecimal margen_utilidad,
            @DecimalMin("0.00") BigDecimal precio_final
    ) {
    }

    public record FinanceDto(
            @NotNull @DecimalMin("0.00") BigDecimal precio_costo,
            Long iva_config_id,
            RoundingDto redondeo,
            @NotEmpty @Valid List<PriceListDto> listas_precios
    ) {
    }

    public record LogisticsDto(
            @DecimalMin("0.00") BigDecimal stock_actual,
            @DecimalMin("0.00") BigDecimal stock_minimo,
            @DecimalMin("0.00") BigDecimal stock_ideal,
            @Size(max = 100) String ubicacion,
            Long proveedor_id
    ) {
    }

    public record CreateProductRequest(
            @NotNull @Valid IdentityDto identidad,
            @NotNull @Valid FinanceDto finanzas,
            @Valid LogisticsDto logistica
    ) {
    }

    public record UpdateProductRequest(
            @NotNull Long version,
            @NotNull @Valid IdentityDto identidad,
            @NotNull @Valid FinanceDto finanzas,
            @Valid LogisticsDto logistica,
            @Size(max = 100) String motivo_cambio_precio
    ) {
    }

    public record BulkPriceUpdateRequest(
            @NotNull BigDecimal porcentaje,
            Long categoria_config_id,
            Long marca_config_id,
            List<Long> product_ids,
            RoundingDto redondeo,
            @Size(max = 100) String motivo
    ) {
    }

    public record RestockItemRequest(
            @NotNull @JsonAlias("producto_id") Long productoId,
            @NotNull @DecimalMin("0.0001") @JsonAlias("cantidad_recibida") BigDecimal cantidadRecibida,
            @DecimalMin("0.00") @JsonAlias("nuevo_precio_costo") BigDecimal nuevoPrecioCosto,
            @JsonAlias("actualizar_precios") Boolean actualizarPrecios
    ) {
    }

    public record RestockRequest(
            @JsonAlias("proveedor_id") Long proveedorId,
            @Size(max = 100) String observacion,
            @Size(max = 100) String motivo,
            @NotEmpty @Valid List<RestockItemRequest> items
    ) {
        String resolvedMotivo() {
            if (observacion != null && !observacion.isBlank()) {
                return observacion;
            }
            if (motivo != null && !motivo.isBlank()) {
                return motivo;
            }
            return null;
        }
    }

    public record RestockResponse(
            int productos_actualizados,
            BigDecimal total_unidades_ingresadas,
            BigDecimal monto_total_estimado
    ) {
        static RestockResponse from(RestockProductsUseCase.RestockResult r) {
            return new RestockResponse(
                    r.productosActualizados(),
                    r.totalUnidadesIngresadas(),
                    r.montoTotalEstimado()
            );
        }
    }

    public record ProductPriceResponse(
            Long id,
            int nro_lista,
            BigDecimal margen_utilidad,
            BigDecimal precio_final
    ) {
        static ProductPriceResponse from(ProductPrice p) {
            return new ProductPriceResponse(p.id(), p.nroLista(), p.margenUtilidad(), p.precioFinal());
        }
    }

    public record ProductResponse(
            Long id,
            Long elemento_id,
            Long company_id,
            String codigo_barras,
            String nombre,
            String descripcion,
            Long marca_config_id,
            Long categoria_config_id,
            Long unidad_config_id,
            String imagen_url,
            Long proveedor_id,
            Long iva_config_id,
            BigDecimal precio_costo,
            BigDecimal precio_lista_1,
            BigDecimal stock_actual,
            BigDecimal stock_minimo,
            BigDecimal stock_ideal,
            boolean stock_critico,
            String ubicacion,
            boolean visible,
            Long version,
            Instant precio_actualizado_at,
            long dias_desde_cambio_precio,
            Instant ultima_venta_at,
            List<ProductPriceResponse> listas_precios
    ) {
        static ProductResponse from(Product p) {
            Instant now = Instant.now();
            return new ProductResponse(
                    p.id(),
                    p.element().id(),
                    p.companyId(),
                    p.element().codigoBarras(),
                    p.element().nombre(),
                    p.element().descripcion(),
                    p.element().marcaConfigId(),
                    p.element().categoriaConfigId(),
                    p.element().unidadConfigId(),
                    p.element().imagenUrl(),
                    p.proveedorId(),
                    p.ivaConfigId(),
                    p.precioCosto(),
                    p.getPrecioLista1(),
                    p.stockActual(),
                    p.stockMinimo(),
                    p.stockIdeal(),
                    p.isStockCritico(),
                    p.ubicacion(),
                    p.visible(),
                    p.version(),
                    p.precioActualizadoAt(),
                    p.diasDesdeUltimoCambioPrecio(now),
                    p.ultimaVentaAt(),
                    p.listasPrecios().stream().map(ProductPriceResponse::from).toList()
            );
        }
    }

    public record PagedProductsResponse(
            List<ProductResponse> items,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {
    }

    public record PriceHistoryResponse(
            Long id,
            Long producto_id,
            Long user_id,
            BigDecimal precio_costo_anterior,
            BigDecimal precio_costo_nuevo,
            BigDecimal precio_lista1_anterior,
            BigDecimal precio_lista1_nuevo,
            String motivo,
            Instant fecha_cambio
    ) {
        static PriceHistoryResponse from(PriceHistoryEntry e) {
            return new PriceHistoryResponse(
                    e.id(),
                    e.productoId(),
                    e.userId(),
                    e.precioCostoAnterior(),
                    e.precioCostoNuevo(),
                    e.precioLista1Anterior(),
                    e.precioLista1Nuevo(),
                    e.motivo(),
                    e.fechaCambio()
            );
        }
    }

    @GetMapping
    public ResponseEntity<PagedProductsResponse> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Long categoriaId,
            @RequestParam(required = false) Long marcaId,
            @RequestParam(defaultValue = "false") boolean soloStockCritico,
            @RequestParam(defaultValue = "false") boolean includeHidden,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        var result = searchProductsQuery.search(
                new SearchProductsQuery.SearchFilter(q, categoriaId, marcaId, soloStockCritico, includeHidden),
                page,
                size
        );
        return ResponseEntity.ok(new PagedProductsResponse(
                result.items().stream().map(ProductResponse::from).toList(),
                result.page(),
                result.size(),
                result.totalElements(),
                result.totalPages()
        ));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ProductResponse.from(searchProductsQuery.getById(id)));
    }

    @PostMapping
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody CreateProductRequest request) {
        Product created = manageProductUseCase.create(new ManageProductUseCase.CreateProductCommand(
                toIdentityInput(request.identidad()),
                toFinanceInput(request.finanzas()),
                toLogisticsInput(request.logistica())
        ));
        return ResponseEntity.status(HttpStatus.CREATED).body(ProductResponse.from(created));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ProductResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateProductRequest request
    ) {
        Product updated = manageProductUseCase.update(
                id,
                new ManageProductUseCase.UpdateProductCommand(
                        request.version(),
                        toIdentityInput(request.identidad()),
                        toFinanceInput(request.finanzas()),
                        toLogisticsInput(request.logistica()),
                        request.motivo_cambio_precio()
                )
        );
        return ResponseEntity.ok(ProductResponse.from(updated));
    }

    @PatchMapping("/{id}/deactivate")
    public ResponseEntity<ProductResponse> deactivate(@PathVariable Long id) {
        return ResponseEntity.ok(ProductResponse.from(manageProductUseCase.deactivate(id)));
    }

    @PatchMapping("/{id}/reactivate")
    public ResponseEntity<ProductResponse> reactivate(@PathVariable Long id) {
        return ResponseEntity.ok(ProductResponse.from(manageProductUseCase.reactivate(id)));
    }

    @PostMapping("/precios/masivo")
    public ResponseEntity<BulkPriceUpdateUseCase.BulkPriceUpdateResult> bulkPriceUpdate(
            @Valid @RequestBody BulkPriceUpdateRequest request
    ) {
        var result = bulkPriceUpdateUseCase.applyBulkPercentage(
                new BulkPriceUpdateUseCase.BulkPriceUpdateCommand(
                        request.porcentaje(),
                        request.categoria_config_id(),
                        request.marca_config_id(),
                        request.product_ids(),
                        request.redondeo() != null ? request.redondeo().toDomain() : RoundingRule.none(),
                        request.motivo()
                )
        );
        return ResponseEntity.ok(result);
    }

    @PostMapping("/ingreso-stock")
    public ResponseEntity<RestockResponse> restock(@Valid @RequestBody RestockRequest request) {
        var result = restockProductsUseCase.restock(new RestockProductsUseCase.RestockCommand(
                request.proveedorId(),
                request.resolvedMotivo(),
                request.items().stream()
                        .map(i -> new RestockProductsUseCase.RestockItemInput(
                                i.productoId(),
                                i.cantidadRecibida(),
                                i.nuevoPrecioCosto(),
                                i.actualizarPrecios() == null || i.actualizarPrecios()
                        ))
                        .toList()
        ));
        return ResponseEntity.ok(RestockResponse.from(result));
    }

    public record CsvRowErrorResponse(
            int fila,
            String codigo_barras,
            String motivo
    ) {
        static CsvRowErrorResponse from(ImportProductsCsvUseCase.CsvRowError err) {
            return new CsvRowErrorResponse(err.fila(), err.codigoBarras(), err.motivo());
        }
    }

    public record CsvImportResponse(
            int total_filas,
            int importados,
            int errores,
            List<CsvRowErrorResponse> detalle_errores
    ) {
        static CsvImportResponse from(ImportProductsCsvUseCase.CsvImportResult r) {
            return new CsvImportResponse(
                    r.totalFilas(),
                    r.importados(),
                    r.errores(),
                    r.detalleErrores().stream().map(CsvRowErrorResponse::from).toList()
            );
        }
    }

    @GetMapping("/{id}/historico-precios")
    public ResponseEntity<List<PriceHistoryResponse>> getPriceHistory(@PathVariable Long id) {
        List<PriceHistoryResponse> history = getPriceHistoryQuery.getHistory(id).stream()
                .map(PriceHistoryResponse::from)
                .toList();
        return ResponseEntity.ok(history);
    }

    @PostMapping(value = "/importar-csv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CsvImportResponse> importCsv(@RequestParam("file") MultipartFile file) throws IOException {
        var result = importProductsCsvUseCase.importCsv(file.getInputStream(), file.getOriginalFilename());
        return ResponseEntity.ok(CsvImportResponse.from(result));
    }

    private ManageProductUseCase.IdentityInput toIdentityInput(IdentityDto dto) {
        return new ManageProductUseCase.IdentityInput(
                dto.codigo_barras(),
                dto.nombre(),
                dto.descripcion(),
                dto.marca_config_id(),
                dto.categoria_config_id(),
                dto.unidad_config_id(),
                dto.imagen_url()
        );
    }

    private ManageProductUseCase.FinanceInput toFinanceInput(FinanceDto dto) {
        return new ManageProductUseCase.FinanceInput(
                dto.precio_costo(),
                dto.iva_config_id(),
                dto.redondeo() != null ? dto.redondeo().toDomain() : RoundingRule.none(),
                dto.listas_precios().stream()
                        .map(l -> new ManageProductUseCase.PriceListInput(
                                l.nro_lista(), l.margen_utilidad(), l.precio_final()))
                        .toList()
        );
    }

    private ManageProductUseCase.LogisticsInput toLogisticsInput(LogisticsDto dto) {
        if (dto == null) {
            return null;
        }
        return new ManageProductUseCase.LogisticsInput(
                dto.stock_actual(),
                dto.stock_minimo(),
                dto.stock_ideal(),
                dto.ubicacion(),
                dto.proveedor_id()
        );
    }
}
