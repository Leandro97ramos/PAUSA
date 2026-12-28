package com.pausa.api.inventory.application.service;

import com.pausa.api.config.domain.port.out.ConfigLookupPort;
import com.pausa.api.config.domain.port.out.ConfigValidationPort;
import com.pausa.api.contacts.domain.port.out.SupplierValidationPort;
import com.pausa.api.inventory.domain.exception.InventoryValidationException;
import com.pausa.api.inventory.domain.model.*;
import com.pausa.api.inventory.domain.port.in.BulkPriceUpdateUseCase;
import com.pausa.api.inventory.domain.port.in.GetPriceHistoryQuery;
import com.pausa.api.inventory.domain.port.in.ManageProductUseCase;
import com.pausa.api.inventory.domain.port.in.RestockProductsUseCase;
import com.pausa.api.inventory.domain.port.in.SearchProductsQuery;
import com.pausa.api.inventory.domain.port.out.ElementRepositoryPort;
import com.pausa.api.inventory.domain.port.out.PriceHistoryRepositoryPort;
import com.pausa.api.inventory.domain.port.out.ProductRepositoryPort;
import com.pausa.api.shared.domain.exception.ConflictException;
import com.pausa.api.shared.domain.exception.ResourceNotFoundException;
import com.pausa.api.shared.domain.port.out.CurrentUserPort;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class InventoryService implements
        ManageProductUseCase,
        SearchProductsQuery,
        BulkPriceUpdateUseCase,
        RestockProductsUseCase,
        GetPriceHistoryQuery {

    private static final String HEADER_MARCAS = "MARCAS";
    private static final String HEADER_CATEGORIAS = "CATEGORIAS";
    private static final String HEADER_UNIDADES = "UNIDADES_MEDIDA";
    private static final String HEADER_IVA = "ALICUOTAS_IVA";
    private static final String HEADER_REDONDEO = "UNIDADES_REDONDEO";

    private final ElementRepositoryPort elementRepository;
    private final ProductRepositoryPort productRepository;
    private final PriceHistoryRepositoryPort priceHistoryRepository;
    private final ConfigValidationPort configValidationPort;
    private final ConfigLookupPort configLookupPort;
    private final SupplierValidationPort supplierValidationPort;
    private final CurrentUserPort currentUserPort;

    public InventoryService(
            ElementRepositoryPort elementRepository,
            ProductRepositoryPort productRepository,
            PriceHistoryRepositoryPort priceHistoryRepository,
            ConfigValidationPort configValidationPort,
            ConfigLookupPort configLookupPort,
            SupplierValidationPort supplierValidationPort,
            CurrentUserPort currentUserPort
    ) {
        this.elementRepository = elementRepository;
        this.productRepository = productRepository;
        this.priceHistoryRepository = priceHistoryRepository;
        this.configValidationPort = configValidationPort;
        this.configLookupPort = configLookupPort;
        this.supplierValidationPort = supplierValidationPort;
        this.currentUserPort = currentUserPort;
    }

    @Override
    @Transactional
    public Product create(CreateProductCommand command) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        Long userId = currentUserPort.getCurrentUserId();

        validateCatalogReferences(command.identidad(), command.finanzas().ivaConfigId(), companyId);

        LogisticsInput logistics = command.logistica();
        if (logistics != null && logistics.proveedorId() != null) {
            supplierValidationPort.validateSupplierBelongsToCompany(logistics.proveedorId(), companyId);
        }

        String rawBarcode = command.identidad().codigoBarras();
        String barcode = (rawBarcode == null || rawBarcode.isBlank())
                ? generateUniqueInternalBarcode(companyId)
                : rawBarcode.trim();
        Element element = elementRepository.findByCodigoBarras(barcode)
                .map(existingElement -> {
                    // RN-INV-02: No duplicar (elemento_id, company_id)
                    if (productRepository.existsByElementoIdAndCompanyId(existingElement.id(), companyId)) {
                        throw new ConflictException(
                                "INV_DUPLICATE_BARCODE",
                                "Ya existe un producto registrado con el código de barras " + barcode
                        );
                    }
                    // Anti-fuga: si el elemento fue creado con referencias privadas de otra empresa, sanearlas a globales
                    return sanitizeSharedElementCatalogRefs(
                            existingElement,
                            command.identidad().marcaConfigId(),
                            command.identidad().categoriaConfigId(),
                            command.identidad().unidadConfigId(),
                            companyId
                    );
                })
                .orElseGet(() -> elementRepository.save(new Element(
                        null,
                        barcode,
                        command.identidad().nombre().trim(),
                        command.identidad().descripcion(),
                        command.identidad().marcaConfigId(),
                        command.identidad().categoriaConfigId(),
                        command.identidad().unidadConfigId(),
                        command.identidad().imagenUrl(),
                        Instant.now()
                )));

        RoundingRule resolvedRounding = resolveRoundingRule(command.finanzas().redondeo(), companyId);
        List<ProductPrice> computedPrices = computePriceLists(
                command.finanzas().precioCosto(),
                command.finanzas().listasPrecios(),
                resolvedRounding,
                null
        );

        Instant now = Instant.now();
        Product toSave = new Product(
                null,
                element,
                companyId,
                logistics != null ? logistics.proveedorId() : null,
                command.finanzas().ivaConfigId(),
                command.finanzas().precioCosto(),
                logistics != null && logistics.stockActual() != null ? logistics.stockActual() : BigDecimal.ZERO,
                logistics != null && logistics.stockMinimo() != null ? logistics.stockMinimo() : BigDecimal.ZERO,
                logistics != null && logistics.stockIdeal() != null ? logistics.stockIdeal() : BigDecimal.ZERO,
                logistics != null ? logistics.ubicacion() : null,
                true,
                0L,
                now,
                null,
                now,
                computedPrices
        );

        Product saved = productRepository.save(toSave);

        // RN-INV-03: Registro inicial en histórico de precios
        BigDecimal lista1 = saved.getPrecioLista1();
        priceHistoryRepository.save(new PriceHistoryEntry(
                null,
                saved.id(),
                userId,
                saved.precioCosto(),
                saved.precioCosto(),
                lista1,
                lista1,
                "ALTA_INICIAL",
                now
        ));

        return saved;
    }

    @Override
    @Transactional
    public Product update(Long productId, UpdateProductCommand command) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        Long userId = currentUserPort.getCurrentUserId();

        Product existing = productRepository.findByIdAndCompanyId(productId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "INV_PRODUCT_NOT_FOUND",
                        "Producto no encontrado: " + productId
                ));

        // RN-INV-04: Bloqueo optimista explícito
        if (command.version() != null && !command.version().equals(existing.version())) {
            throw new OptimisticLockingFailureException(
                    "El producto fue modificado por otro usuario (versión esperada "
                            + existing.version() + ", recibida " + command.version() + ")"
            );
        }

        LogisticsInput logistics = command.logistica();
        if (logistics != null && logistics.proveedorId() != null) {
            supplierValidationPort.validateSupplierBelongsToCompany(logistics.proveedorId(), companyId);
        }

        String rawBarcode = command.identidad().codigoBarras();
        String newBarcode = (rawBarcode == null || rawBarcode.isBlank())
                ? existing.element().codigoBarras()
                : rawBarcode.trim();
        String newNombre = command.identidad().nombre().trim();
        boolean identityChanged = !java.util.Objects.equals(existing.element().codigoBarras(), newBarcode)
                || !java.util.Objects.equals(existing.element().nombre(), newNombre)
                || !java.util.Objects.equals(existing.element().descripcion(), command.identidad().descripcion())
                || !java.util.Objects.equals(existing.element().marcaConfigId(), command.identidad().marcaConfigId())
                || !java.util.Objects.equals(existing.element().categoriaConfigId(), command.identidad().categoriaConfigId())
                || !java.util.Objects.equals(existing.element().unidadConfigId(), command.identidad().unidadConfigId())
                || !java.util.Objects.equals(existing.element().imagenUrl(), command.identidad().imagenUrl());

        Element updatedElement = existing.element();
        if (!identityChanged) {
            // Caso 1: solo se editan datos propios de productos (costo, precios, IVA, stock, ubicación, proveedor)
            if (command.finanzas().ivaConfigId() != null) {
                configValidationPort.validateDetailBelongsToHeader(command.finanzas().ivaConfigId(), HEADER_IVA, companyId);
            }
        } else {
            boolean sharedElement = productRepository.existsByElementoIdAndCompanyIdNot(existing.element().id(), companyId);
            if (sharedElement) {
                // Caso 2: el elemento es compartido con otra sucursal -> no permitir modificar datos maestros
                throw new ConflictException(
                        "INV_SHARED_ELEMENT_IMMUTABLE",
                        "Los datos maestros del artículo (código de barras, nombre, marca, categoría, unidad o imagen) "
                                + "son compartidos con otra sucursal y no pueden modificarse. Solo podés editar precios, "
                                + "stock, ubicación, IVA o proveedor."
                );
            }

            // Caso 3: el elemento pertenece exclusivamente a este kiosco
            validateCatalogReferences(command.identidad(), command.finanzas().ivaConfigId(), companyId);
            if (elementRepository.existsByCodigoBarrasAndIdNot(newBarcode, existing.element().id())) {
                throw new ConflictException(
                        "INV_DUPLICATE_BARCODE",
                        "El código de barras " + newBarcode + " ya pertenece a otro artículo"
                );
            }

            updatedElement = elementRepository.save(new Element(
                    existing.element().id(),
                    newBarcode,
                    newNombre,
                    command.identidad().descripcion(),
                    command.identidad().marcaConfigId(),
                    command.identidad().categoriaConfigId(),
                    command.identidad().unidadConfigId(),
                    command.identidad().imagenUrl(),
                    existing.element().createdAt()
            ));
        }

        RoundingRule resolvedRounding = resolveRoundingRule(command.finanzas().redondeo(), companyId);
        List<ProductPrice> computedPrices = computePriceLists(
                command.finanzas().precioCosto(),
                command.finanzas().listasPrecios(),
                resolvedRounding,
                existing.id()
        );

        BigDecimal previousCost = existing.precioCosto();
        BigDecimal newCost = command.finanzas().precioCosto();
        BigDecimal previousLista1 = existing.getPrecioLista1();
        BigDecimal newLista1 = computedPrices.stream()
                .filter(p -> p.nroLista() == 1)
                .map(ProductPrice::precioFinal)
                .findFirst()
                .orElse(BigDecimal.ZERO);

        boolean priceChanged = previousCost.compareTo(newCost) != 0
                || previousLista1.compareTo(newLista1) != 0;

        Instant now = Instant.now();
        Product toUpdate = new Product(
                existing.id(),
                updatedElement,
                companyId,
                logistics != null ? logistics.proveedorId() : existing.proveedorId(),
                command.finanzas().ivaConfigId(),
                newCost,
                logistics != null && logistics.stockActual() != null ? logistics.stockActual() : existing.stockActual(),
                logistics != null && logistics.stockMinimo() != null ? logistics.stockMinimo() : existing.stockMinimo(),
                logistics != null && logistics.stockIdeal() != null ? logistics.stockIdeal() : existing.stockIdeal(),
                logistics != null ? logistics.ubicacion() : existing.ubicacion(),
                existing.visible(),
                command.version() != null ? command.version() : existing.version(),
                priceChanged ? now : existing.precioActualizadoAt(),
                existing.ultimaVentaAt(),
                now,
                computedPrices
        );

        Product saved = productRepository.save(toUpdate);

        // RN-INV-03: Auditoría de precios si cambió costo o Lista 1
        if (priceChanged) {
            String motivo = command.motivoCambioPrecio() != null && !command.motivoCambioPrecio().isBlank()
                    ? command.motivoCambioPrecio().trim()
                    : "EDICION_MANUAL";
            priceHistoryRepository.save(new PriceHistoryEntry(
                    null,
                    saved.id(),
                    userId,
                    previousCost,
                    newCost,
                    previousLista1,
                    newLista1,
                    motivo,
                    now
            ));
        }

        return saved;
    }

    @Override
    @Transactional
    public Product deactivate(Long productId) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        Product existing = productRepository.findByIdAndCompanyId(productId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "INV_PRODUCT_NOT_FOUND",
                        "Producto no encontrado: " + productId
                ));

        Product deactivated = new Product(
                existing.id(),
                existing.element(),
                existing.companyId(),
                existing.proveedorId(),
                existing.ivaConfigId(),
                existing.precioCosto(),
                existing.stockActual(),
                existing.stockMinimo(),
                existing.stockIdeal(),
                existing.ubicacion(),
                false,
                existing.version(),
                existing.precioActualizadoAt(),
                existing.ultimaVentaAt(),
                Instant.now(),
                existing.listasPrecios()
        );
        return productRepository.save(deactivated);
    }

    @Override
    @Transactional
    public Product reactivate(Long productId) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        Product existing = productRepository.findByIdAndCompanyId(productId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "INV_PRODUCT_NOT_FOUND",
                        "Producto no encontrado: " + productId
                ));

        if (existing.visible()) {
            return existing;
        }

        Product reactivated = new Product(
                existing.id(),
                existing.element(),
                existing.companyId(),
                existing.proveedorId(),
                existing.ivaConfigId(),
                existing.precioCosto(),
                existing.stockActual(),
                existing.stockMinimo(),
                existing.stockIdeal(),
                existing.ubicacion(),
                true,
                existing.version(),
                existing.precioActualizadoAt(),
                existing.ultimaVentaAt(),
                Instant.now(),
                existing.listasPrecios()
        );
        return productRepository.save(reactivated);
    }

    private String generateUniqueInternalBarcode(Long companyId) {
        String prefix = "INT-" + companyId + "-";
        long maxSeq = 0L;
        List<String> existingCodes = elementRepository.findCodigoBarrasByPrefix(prefix);
        if (existingCodes != null) {
            for (String code : existingCodes) {
                if (code != null && code.startsWith(prefix)) {
                    String suffix = code.substring(prefix.length());
                    try {
                        long seq = Long.parseLong(suffix);
                        if (seq > maxSeq) {
                            maxSeq = seq;
                        }
                    } catch (NumberFormatException ignored) {
                        // Ignorar códigos con sufijo no numérico que compartan el mismo prefijo
                    }
                }
            }
        }

        long nextSeq = maxSeq + 1L;
        String candidate = formatInternalBarcode(prefix, nextSeq);
        while (elementRepository.existsByCodigoBarras(candidate)) {
            nextSeq++;
            candidate = formatInternalBarcode(prefix, nextSeq);
        }
        return candidate;
    }

    private static String formatInternalBarcode(String prefix, long sequence) {
        return prefix + String.format("%06d", sequence);
    }

    @Override
    public PagedResult<Product> search(SearchFilter filter, int page, int size) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        return productRepository.search(companyId, filter, Math.max(page, 0), Math.min(Math.max(size, 1), 100));
    }

    @Override
    public Product getById(Long productId) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        return productRepository.findByIdAndCompanyId(productId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "INV_PRODUCT_NOT_FOUND",
                        "Producto no encontrado: " + productId
                ));
    }

    @Override
    @Transactional
    public BulkPriceUpdateResult applyBulkPercentage(BulkPriceUpdateCommand command) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        Long userId = currentUserPort.getCurrentUserId();

        List<Product> targets = productRepository.findForBulkUpdate(
                companyId,
                command.categoriaConfigId(),
                command.marcaConfigId(),
                command.productIds()
        );

        Instant now = Instant.now();
        String motivo = command.motivo() != null && !command.motivo().isBlank()
                ? command.motivo().trim()
                : "AUMENTO_MASIVO_PORCENTAJE";
        RoundingRule roundingRule = resolveRoundingRule(command.redondeo(), companyId);

        int updatedCount = 0;
        for (Product existing : targets) {
            BigDecimal previousCost = existing.precioCosto();
            BigDecimal previousLista1 = existing.getPrecioLista1();

            BigDecimal newCost = PricingCalculator.applyPercentageAdjustment(previousCost, command.porcentaje());
            List<ProductPrice> recalculatedLists = existing.listasPrecios().stream()
                    .map(list -> new ProductPrice(
                            list.id(),
                            existing.id(),
                            list.nroLista(),
                            list.margenUtilidad(),
                            PricingCalculator.calculateFinalPrice(newCost, list.margenUtilidad(), roundingRule)
                    ))
                    .toList();

            Product updated = new Product(
                    existing.id(),
                    existing.element(),
                    existing.companyId(),
                    existing.proveedorId(),
                    existing.ivaConfigId(),
                    newCost,
                    existing.stockActual(),
                    existing.stockMinimo(),
                    existing.stockIdeal(),
                    existing.ubicacion(),
                    existing.visible(),
                    existing.version(),
                    now,
                    existing.ultimaVentaAt(),
                    now,
                    recalculatedLists
            );

            Product saved = productRepository.save(updated);
            BigDecimal newLista1 = saved.getPrecioLista1();

            if (previousCost.compareTo(newCost) != 0 || previousLista1.compareTo(newLista1) != 0) {
                priceHistoryRepository.save(new PriceHistoryEntry(
                        null,
                        saved.id(),
                        userId,
                        previousCost,
                        newCost,
                        previousLista1,
                        newLista1,
                        motivo,
                        now
                ));
            }
            updatedCount++;
        }

        return new BulkPriceUpdateResult(updatedCount);
    }

    @Override
    @Transactional
    public RestockResult restock(RestockCommand command) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        Long userId = currentUserPort.getCurrentUserId();

        if (command == null || command.items() == null || command.items().isEmpty()) {
            throw new InventoryValidationException(
                    "INV_RESTOCK_EMPTY",
                    "Debe incluir al menos un producto para ingresar mercadería"
            );
        }

        if (command.proveedorId() != null) {
            supplierValidationPort.validateSupplierBelongsToCompany(command.proveedorId(), companyId);
        }

        Instant now = Instant.now();
        String rawMotivo = (command.motivo() != null && !command.motivo().isBlank())
                ? command.motivo().trim()
                : "INGRESO_MERCADERIA";
        String motivo = rawMotivo.length() > 100 ? rawMotivo.substring(0, 100) : rawMotivo;

        Set<Long> updatedProductIds = new HashSet<>();
        BigDecimal totalUnidades = BigDecimal.ZERO.setScale(4, java.math.RoundingMode.HALF_UP);
        BigDecimal montoTotal = BigDecimal.ZERO.setScale(4, java.math.RoundingMode.HALF_UP);

        for (RestockItemInput item : command.items()) {
            if (item.productoId() == null) {
                throw new InventoryValidationException("INV_RESTOCK_PRODUCT_REQUIRED", "El productoId es obligatorio");
            }
            if (item.cantidadRecibida() == null || item.cantidadRecibida().compareTo(BigDecimal.ZERO) <= 0) {
                throw new InventoryValidationException(
                        "INV_RESTOCK_INVALID_QTY",
                        "La cantidad recibida debe ser mayor a cero"
                );
            }
            if (item.nuevoPrecioCosto() != null && item.nuevoPrecioCosto().compareTo(BigDecimal.ZERO) < 0) {
                throw new InventoryValidationException(
                        "INV_RESTOCK_INVALID_COST",
                        "El nuevo precio de costo no puede ser negativo"
                );
            }

            Product existing = productRepository.findByIdAndCompanyId(item.productoId(), companyId)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "INV_PRODUCT_NOT_FOUND",
                            "Producto no encontrado: " + item.productoId()
                    ));

            if (!existing.visible()) {
                throw new InventoryValidationException(
                        "INV_PRODUCT_INACTIVE",
                        "El producto '" + existing.element().nombre() + "' se encuentra desactivado"
                );
            }

            BigDecimal cantidad = item.cantidadRecibida().setScale(4, java.math.RoundingMode.HALF_UP);
            productRepository.addStockAtomically(existing.id(), companyId, cantidad, now);

            BigDecimal previousCost = existing.precioCosto() != null ? existing.precioCosto() : BigDecimal.ZERO;
            BigDecimal appliedCost = previousCost;

            if (item.nuevoPrecioCosto() != null && item.nuevoPrecioCosto().compareTo(previousCost) != 0) {
                BigDecimal newCost = item.nuevoPrecioCosto().setScale(4, java.math.RoundingMode.HALF_UP);
                appliedCost = newCost;

                // Recargar la entidad luego del UPDATE atómico para preservar stock_actual y @Version actualizados
                Product current = productRepository.findByIdAndCompanyId(existing.id(), companyId)
                        .orElse(existing);
                BigDecimal previousLista1 = current.getPrecioLista1();

                List<ProductPrice> nextPriceLists = item.actualizarPrecios()
                        ? current.listasPrecios().stream()
                                .map(list -> new ProductPrice(
                                        list.id(),
                                        current.id(),
                                        list.nroLista(),
                                        list.margenUtilidad(),
                                        PricingCalculator.calculateFinalPrice(
                                                newCost,
                                                list.margenUtilidad(),
                                                RoundingRule.none()
                                        )
                                ))
                                .toList()
                        : current.listasPrecios();

                Product toUpdate = new Product(
                        current.id(),
                        current.element(),
                        current.companyId(),
                        current.proveedorId(),
                        current.ivaConfigId(),
                        newCost,
                        current.stockActual(),
                        current.stockMinimo(),
                        current.stockIdeal(),
                        current.ubicacion(),
                        current.visible(),
                        current.version(),
                        now,
                        current.ultimaVentaAt(),
                        now,
                        nextPriceLists
                );

                Product saved = productRepository.save(toUpdate);
                BigDecimal newLista1 = saved.getPrecioLista1();

                priceHistoryRepository.save(new PriceHistoryEntry(
                        null,
                        saved.id(),
                        userId,
                        previousCost,
                        newCost,
                        previousLista1,
                        newLista1,
                        motivo,
                        now
                ));
            }

            updatedProductIds.add(existing.id());
            totalUnidades = totalUnidades.add(cantidad).setScale(4, java.math.RoundingMode.HALF_UP);
            montoTotal = montoTotal.add(cantidad.multiply(appliedCost)).setScale(4, java.math.RoundingMode.HALF_UP);
        }

        return new RestockResult(updatedProductIds.size(), totalUnidades, montoTotal);
    }

    @Override
    public List<PriceHistoryEntry> getHistory(Long productId) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        productRepository.findByIdAndCompanyId(productId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "INV_PRODUCT_NOT_FOUND",
                        "Producto no encontrado: " + productId
                ));
        return priceHistoryRepository.findByProductIdOrderByFechaDesc(productId);
    }

    private RoundingRule resolveRoundingRule(RoundingRule raw, Long companyId) {
        if (raw == null) {
            return RoundingRule.none();
        }
        if (raw.codigo() != null && !raw.codigo().isBlank()) {
            var configOpt = configLookupPort.findDetailByHeaderAndCode(
                    HEADER_REDONDEO, raw.codigo().trim(), companyId
            );
            if (configOpt.isPresent()) {
                var attrs = configOpt.get().attribute();
                if (attrs != null && attrs.get("direccion") != null) {
                    RoundingRule.RoundingDirection dir = RoundingRule.RoundingDirection.valueOf(
                            String.valueOf(attrs.get("direccion")).trim().toUpperCase(java.util.Locale.ROOT)
                    );
                    if (dir == RoundingRule.RoundingDirection.NINGUNO) {
                        return RoundingRule.none();
                    }
                    int multiplo = new BigDecimal(String.valueOf(attrs.get("multiplo"))).intValueExact();
                    return RoundingRule.of(dir, multiplo);
                }
            }
            if (raw.direction() != null) {
                return raw;
            }
            return RoundingRule.fromClassicCode(raw.codigo()).orElseThrow(() ->
                    new InventoryValidationException(
                            "INV_INVALID_ROUNDING_RULE",
                            "Regla de redondeo no encontrada en UNIDADES_REDONDEO: '" + raw.codigo() + "'"
                    )
            );
        }
        return raw;
    }

    private Element sanitizeSharedElementCatalogRefs(
            Element existingElement,
            Long preferredMarcaId,
            Long preferredCategoriaId,
            Long preferredUnidadId,
            Long currentCompanyId
    ) {
        Long resolvedMarcaId = resolveSafeSharedRef(
                existingElement.marcaConfigId(), preferredMarcaId, HEADER_MARCAS, "GENERICA", currentCompanyId
        );
        Long resolvedCategoriaId = resolveSafeSharedRef(
                existingElement.categoriaConfigId(), preferredCategoriaId, HEADER_CATEGORIAS, "ALMACEN", currentCompanyId
        );
        Long resolvedUnidadId = resolveSafeSharedRef(
                existingElement.unidadConfigId(), preferredUnidadId, HEADER_UNIDADES, "UNIDAD", currentCompanyId
        );

        boolean changed = !java.util.Objects.equals(existingElement.marcaConfigId(), resolvedMarcaId)
                || !java.util.Objects.equals(existingElement.categoriaConfigId(), resolvedCategoriaId)
                || !java.util.Objects.equals(existingElement.unidadConfigId(), resolvedUnidadId);

        if (!changed) {
            return existingElement;
        }

        return elementRepository.save(new Element(
                existingElement.id(),
                existingElement.codigoBarras(),
                existingElement.nombre(),
                existingElement.descripcion(),
                resolvedMarcaId,
                resolvedCategoriaId,
                resolvedUnidadId,
                existingElement.imagenUrl(),
                existingElement.createdAt()
        ));
    }

    private Long resolveSafeSharedRef(
            Long currentRefId,
            Long preferredRefId,
            String headerCode,
            String fallbackGlobalCode,
            Long currentCompanyId
    ) {
        if (!configLookupPort.isOwnedByOtherCompany(currentRefId, currentCompanyId)) {
            return currentRefId;
        }
        if (preferredRefId != null && configLookupPort.isGlobalDetail(preferredRefId)) {
            return preferredRefId;
        }
        return configLookupPort.findGlobalDetailByHeaderAndCode(headerCode, fallbackGlobalCode)
                .map(ConfigLookupPort.ConfigDetailSummary::id)
                .orElse(currentRefId);
    }

    private void validateCatalogReferences(IdentityInput identity, Long ivaConfigId, Long companyId) {
        configValidationPort.validateDetailBelongsToHeader(identity.marcaConfigId(), HEADER_MARCAS, companyId);
        configValidationPort.validateDetailBelongsToHeader(identity.categoriaConfigId(), HEADER_CATEGORIAS, companyId);
        configValidationPort.validateDetailBelongsToHeader(identity.unidadConfigId(), HEADER_UNIDADES, companyId);
        if (ivaConfigId != null) {
            configValidationPort.validateDetailBelongsToHeader(ivaConfigId, HEADER_IVA, companyId);
        }
    }

    private List<ProductPrice> computePriceLists(
            BigDecimal precioCosto,
            List<PriceListInput> inputs,
            RoundingRule redondeo,
            Long productId
    ) {
        if (inputs == null || inputs.isEmpty()) {
            throw new IllegalArgumentException("Debe definir al menos la Lista 1 de precios");
        }

        RoundingRule rule = redondeo != null ? redondeo : RoundingRule.none();
        Set<Integer> seenLists = new HashSet<>();

        return inputs.stream()
                .map(input -> {
                    if (input.nroLista() < 1 || input.nroLista() > 5) {
                        throw new IllegalArgumentException("El número de lista debe estar entre 1 y 5");
                    }
                    if (!seenLists.add(input.nroLista())) {
                        throw new InventoryValidationException(
                                "INV_DUPLICATE_PRICE_LIST",
                                "Lista de precio duplicada: " + input.nroLista()
                        );
                    }
                    // RN-INV-01: si llega precio_final sin margen_utilidad, calculamos el margen de forma inversa
                    if (input.margenUtilidad() == null && input.precioFinal() != null) {
                        if (precioCosto == null || precioCosto.compareTo(BigDecimal.ZERO) <= 0) {
                            throw new InventoryValidationException(
                                    "INV_COST_REQUIRED_FOR_MARGIN",
                                    "El precio de costo debe ser mayor a 0 para calcular el margen desde el precio final"
                            );
                        }
                        BigDecimal computedMargin = PricingCalculator.calculateMarginFromFinalPrice(
                                precioCosto,
                                input.precioFinal()
                        );
                        BigDecimal exactFinalPrice = input.precioFinal().setScale(2, java.math.RoundingMode.HALF_UP);
                        return new ProductPrice(null, productId, input.nroLista(), computedMargin, exactFinalPrice);
                    }
                    if (input.margenUtilidad() == null) {
                        throw new InventoryValidationException(
                                "INV_MARGIN_OR_FINAL_PRICE_REQUIRED",
                                "Debe indicar margen_utilidad o precio_final para la lista " + input.nroLista()
                        );
                    }
                    // RN-INV-01: precio_costo ya incluye IVA -> precio_final = redondear(costo * (1 + margen / 100))
                    BigDecimal finalPrice = PricingCalculator.calculateFinalPrice(
                            precioCosto,
                            input.margenUtilidad(),
                            rule
                    );
                    return new ProductPrice(null, productId, input.nroLista(), input.margenUtilidad(), finalPrice);
                })
                .toList();
    }
}
