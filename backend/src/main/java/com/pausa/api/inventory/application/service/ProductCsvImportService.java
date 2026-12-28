package com.pausa.api.inventory.application.service;

import com.pausa.api.config.domain.model.ConfigDetail;
import com.pausa.api.config.domain.port.in.GetCatalogueQuery;
import com.pausa.api.config.domain.port.in.ManageConfigDetailUseCase;
import com.pausa.api.config.domain.port.out.ConfigLookupPort;
import com.pausa.api.inventory.domain.exception.InventoryValidationException;
import com.pausa.api.inventory.domain.model.Element;
import com.pausa.api.inventory.domain.model.PriceHistoryEntry;
import com.pausa.api.inventory.domain.model.PricingCalculator;
import com.pausa.api.inventory.domain.model.Product;
import com.pausa.api.inventory.domain.model.ProductPrice;
import com.pausa.api.inventory.domain.model.RoundingRule;
import com.pausa.api.inventory.domain.port.in.ImportProductsCsvUseCase;
import com.pausa.api.inventory.domain.port.out.ElementRepositoryPort;
import com.pausa.api.inventory.domain.port.out.PriceHistoryRepositoryPort;
import com.pausa.api.inventory.domain.port.out.ProductRepositoryPort;
import com.pausa.api.shared.domain.port.out.CurrentUserPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.Instant;
import java.util.*;

@Service
public class ProductCsvImportService implements ImportProductsCsvUseCase {

    private static final String HEADER_MARCAS = "MARCAS";
    private static final String HEADER_CATEGORIAS = "CATEGORIAS";
    private static final String HEADER_UNIDADES = "UNIDADES_MEDIDA";
    private static final String HEADER_IVA = "ALICUOTAS_IVA";

    private static final List<String> REQUIRED_COLUMNS = List.of(
            "codigo_barras",
            "nombre",
            "marca",
            "categoria",
            "unidad_medida"
    );

    private final ElementRepositoryPort elementRepository;
    private final ProductRepositoryPort productRepository;
    private final PriceHistoryRepositoryPort priceHistoryRepository;
    private final GetCatalogueQuery getCatalogueQuery;
    private final ManageConfigDetailUseCase manageConfigDetailUseCase;
    private final ConfigLookupPort configLookupPort;
    private final CurrentUserPort currentUserPort;
    private final TransactionTemplate transactionTemplate;

    public ProductCsvImportService(
            ElementRepositoryPort elementRepository,
            ProductRepositoryPort productRepository,
            PriceHistoryRepositoryPort priceHistoryRepository,
            GetCatalogueQuery getCatalogueQuery,
            ManageConfigDetailUseCase manageConfigDetailUseCase,
            ConfigLookupPort configLookupPort,
            CurrentUserPort currentUserPort,
            TransactionTemplate transactionTemplate
    ) {
        this.elementRepository = elementRepository;
        this.productRepository = productRepository;
        this.priceHistoryRepository = priceHistoryRepository;
        this.getCatalogueQuery = getCatalogueQuery;
        this.manageConfigDetailUseCase = manageConfigDetailUseCase;
        this.configLookupPort = configLookupPort;
        this.currentUserPort = currentUserPort;
        this.transactionTemplate = transactionTemplate;
    }

    @Override
    public CsvImportResult importCsv(InputStream inputStream, String filename) {
        if (inputStream == null) {
            throw new InventoryValidationException("INV_CSV_EMPTY", "El archivo CSV está vacío.");
        }

        Long companyId = currentUserPort.getCurrentCompanyId();
        Long userId = currentUserPort.getCurrentUserId();

        List<String> lines = readLinesUtf8(inputStream);
        int headerIndex = findFirstNonBlankLine(lines);
        if (headerIndex < 0) {
            throw new InventoryValidationException("INV_CSV_EMPTY", "El archivo CSV no contiene encabezados ni datos.");
        }

        String headerLine = stripBom(lines.get(headerIndex));
        char delimiter = detectDelimiter(headerLine);
        List<String> rawHeaders = parseCsvLine(headerLine, delimiter);

        Map<String, Integer> headerMap = new HashMap<>();
        for (int i = 0; i < rawHeaders.size(); i++) {
            String normalized = normalizeHeader(rawHeaders.get(i));
            if (!normalized.isEmpty()) {
                headerMap.putIfAbsent(normalized, i);
            }
        }

        List<String> missingColumns = REQUIRED_COLUMNS.stream()
                .filter(col -> !headerMap.containsKey(col))
                .toList();

        if (!missingColumns.isEmpty()) {
            throw new InventoryValidationException(
                    "INV_CSV_MISSING_COLUMNS",
                    "Faltan columnas obligatorias en el CSV: " + String.join(", ", missingColumns)
            );
        }

        // Preload catalogs for this company so we reuse existing items and minimize queries
        Map<String, ConfigDetail> brandCache = loadCatalogCache(HEADER_MARCAS);
        Map<String, ConfigDetail> categoryCache = loadCatalogCache(HEADER_CATEGORIAS);
        Map<String, ConfigDetail> unitCache = loadCatalogCache(HEADER_UNIDADES);
        List<ConfigDetail> ivaCatalog = getCatalogueQuery.getCatalogue(HEADER_IVA, false).items();

        Set<String> seenBarcodesInFile = new HashSet<>();
        List<CsvRowError> errors = new ArrayList<>();
        int totalRows = 0;
        int importedCount = 0;

        for (int i = headerIndex + 1; i < lines.size(); i++) {
            String rawLine = lines.get(i);
            if (rawLine == null || rawLine.trim().isEmpty()) {
                continue;
            }

            int rowNumber = i + 1; // 1-based line number in CSV file
            totalRows++;

            List<String> values = parseCsvLine(rawLine, delimiter);
            String barcode = getCell(values, headerMap, "codigo_barras");

            try {
                importSingleRow(
                        rowNumber,
                        values,
                        headerMap,
                        delimiter,
                        companyId,
                        userId,
                        brandCache,
                        categoryCache,
                        unitCache,
                        ivaCatalog,
                        seenBarcodesInFile
                );
                importedCount++;
            } catch (Exception ex) {
                errors.add(new CsvRowError(
                        rowNumber,
                        barcode != null ? barcode : "",
                        ex.getMessage() != null ? ex.getMessage() : "Error inesperado al procesar la fila"
                ));
            }
        }

        return new CsvImportResult(totalRows, importedCount, errors.size(), errors);
    }

    private void importSingleRow(
            int rowNumber,
            List<String> values,
            Map<String, Integer> headerMap,
            char delimiter,
            Long companyId,
            Long userId,
            Map<String, ConfigDetail> brandCache,
            Map<String, ConfigDetail> categoryCache,
            Map<String, ConfigDetail> unitCache,
            List<ConfigDetail> ivaCatalog,
            Set<String> seenBarcodesInFile
    ) {
        String barcode = requireNonBlank(getCell(values, headerMap, "codigo_barras"), "codigo_barras");
        String nombre = requireNonBlank(getCell(values, headerMap, "nombre"), "nombre");
        String marcaName = requireNonBlank(getCell(values, headerMap, "marca"), "marca");
        String categoriaName = requireNonBlank(getCell(values, headerMap, "categoria"), "categoria");
        String unidadName = requireNonBlank(getCell(values, headerMap, "unidad_medida"), "unidad_medida");

        if (barcode.length() > 50) {
            throw new IllegalArgumentException("codigo_barras excede el máximo de 50 caracteres");
        }
        if (nombre.length() > 255) {
            throw new IllegalArgumentException("nombre excede el máximo de 255 caracteres");
        }

        if (!seenBarcodesInFile.add(barcode)) {
            throw new IllegalArgumentException("Código de barras duplicado dentro del mismo archivo CSV: " + barcode);
        }

        String url = getCell(values, headerMap, "url");
        if (url != null && url.length() > 255) {
            throw new IllegalArgumentException("url excede el máximo de 255 caracteres");
        }

        String ubicacion = getCell(values, headerMap, "ubicacion");
        if (ubicacion != null && ubicacion.length() > 100) {
            throw new IllegalArgumentException("ubicacion excede el máximo de 100 caracteres");
        }

        String descripcion = getCell(values, headerMap, "descripcion");

        BigDecimal precioCosto = parseOptionalNonNegativeDecimal(
                getCell(values, headerMap, "precio_costo"), "precio_costo", delimiter
        );
        BigDecimal stockActual = parseOptionalNonNegativeDecimal(
                getCell(values, headerMap, "stock_actual"), "stock_actual", delimiter
        );
        BigDecimal stockMinimo = parseOptionalNonNegativeDecimal(
                getCell(values, headerMap, "stock_minimo"), "stock_minimo", delimiter
        );
        BigDecimal stockIdeal = parseOptionalNonNegativeDecimal(
                getCell(values, headerMap, "stock_ideal"), "stock_ideal", delimiter
        );

        RoundingRule roundingRule = parseOptionalRoundingRule(getCell(values, headerMap, "redondeo"));
        Long ivaConfigId = resolveOptionalIva(getCell(values, headerMap, "alicuota_iva"), ivaCatalog);

        // Execute DB writes per row inside its own transaction so one bad row doesn't roll back valid ones
        transactionTemplate.executeWithoutResult(status -> {
            Optional<Element> existingElementOpt = elementRepository.findByCodigoBarras(barcode);
            if (existingElementOpt.isPresent()
                    && productRepository.existsByElementoIdAndCompanyId(existingElementOpt.get().id(), companyId)) {
                throw new IllegalArgumentException(
                        "Código de barras duplicado en la empresa: " + barcode
                );
            }

            Instant now = Instant.now();
            Element element;
            BigDecimal defaultMargin;
            if (existingElementOpt.isPresent()) {
                Element existingElement = existingElementOpt.get();
                // NO crear ítems privados innecesarios si el elemento ya existe; solo buscar en cache
                ConfigDetail cachedMarca = findInCatalogCache(marcaName, brandCache);
                ConfigDetail cachedCategoria = findInCatalogCache(categoriaName, categoryCache);
                ConfigDetail cachedUnidad = findInCatalogCache(unidadName, unitCache);

                element = sanitizeSharedElementCatalogRefs(
                        existingElement,
                        globalIdOrNull(cachedMarca),
                        globalIdOrNull(cachedCategoria),
                        globalIdOrNull(cachedUnidad),
                        companyId
                );
                defaultMargin = cachedCategoria != null ? extractSuggestedMargin(cachedCategoria) : BigDecimal.ZERO;
            } else {
                ConfigDetail marca = resolveOrCreateCatalogItem(HEADER_MARCAS, marcaName, brandCache);
                ConfigDetail categoria = resolveOrCreateCatalogItem(HEADER_CATEGORIAS, categoriaName, categoryCache);
                ConfigDetail unidad = resolveOrCreateCatalogItem(HEADER_UNIDADES, unidadName, unitCache);

                element = elementRepository.save(new Element(
                        null,
                        barcode,
                        nombre,
                        descripcion,
                        marca.id(),
                        categoria.id(),
                        unidad.id(),
                        url,
                        now
                ));
                defaultMargin = extractSuggestedMargin(categoria);
            }

            BigDecimal cost = precioCosto != null ? precioCosto : BigDecimal.ZERO;
            BigDecimal finalPriceLista1 = PricingCalculator.calculateFinalPrice(cost, defaultMargin, roundingRule);

            List<ProductPrice> priceLists = List.of(
                    new ProductPrice(null, null, 1, defaultMargin, finalPriceLista1)
            );

            Product toSave = new Product(
                    null,
                    element,
                    companyId,
                    null,
                    ivaConfigId,
                    cost,
                    stockActual != null ? stockActual : BigDecimal.ZERO,
                    stockMinimo != null ? stockMinimo : BigDecimal.ZERO,
                    stockIdeal != null ? stockIdeal : BigDecimal.ZERO,
                    ubicacion,
                    true,
                    0L,
                    now,
                    null,
                    now,
                    priceLists
            );

            Product saved = productRepository.save(toSave);

            priceHistoryRepository.save(new PriceHistoryEntry(
                    null,
                    saved.id(),
                    userId,
                    saved.precioCosto(),
                    saved.precioCosto(),
                    finalPriceLista1,
                    finalPriceLista1,
                    "IMPORTACION_CSV",
                    now
            ));
        });
    }

    private Map<String, ConfigDetail> loadCatalogCache(String headerCode) {
        Map<String, ConfigDetail> cache = new HashMap<>();
        List<ConfigDetail> items = getCatalogueQuery.getCatalogue(headerCode, false).items();
        for (ConfigDetail item : items) {
            cache.put(normalizeKey(item.name()), item);
            cache.putIfAbsent(normalizeKey(item.code()), item);
        }
        return cache;
    }

    private ConfigDetail findInCatalogCache(String rawName, Map<String, ConfigDetail> cache) {
        String key = normalizeKey(rawName);
        ConfigDetail existing = cache.get(key);
        if (existing != null) {
            return existing;
        }
        String code = toSlugCode(rawName);
        return cache.get(normalizeKey(code));
    }

    private static Long globalIdOrNull(ConfigDetail detail) {
        return (detail != null && detail.companyId() == null) ? detail.id() : null;
    }

    private Element sanitizeSharedElementCatalogRefs(
            Element existingElement,
            Long preferredGlobalMarcaId,
            Long preferredGlobalCategoriaId,
            Long preferredGlobalUnidadId,
            Long currentCompanyId
    ) {
        Long resolvedMarcaId = resolveSafeSharedRef(
                existingElement.marcaConfigId(), preferredGlobalMarcaId, HEADER_MARCAS, "GENERICA", currentCompanyId
        );
        Long resolvedCategoriaId = resolveSafeSharedRef(
                existingElement.categoriaConfigId(), preferredGlobalCategoriaId, HEADER_CATEGORIAS, "ALMACEN", currentCompanyId
        );
        Long resolvedUnidadId = resolveSafeSharedRef(
                existingElement.unidadConfigId(), preferredGlobalUnidadId, HEADER_UNIDADES, "UNIDAD", currentCompanyId
        );

        boolean changed = !Objects.equals(existingElement.marcaConfigId(), resolvedMarcaId)
                || !Objects.equals(existingElement.categoriaConfigId(), resolvedCategoriaId)
                || !Objects.equals(existingElement.unidadConfigId(), resolvedUnidadId);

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
            Long preferredGlobalRefId,
            String headerCode,
            String fallbackGlobalCode,
            Long currentCompanyId
    ) {
        if (!configLookupPort.isOwnedByOtherCompany(currentRefId, currentCompanyId)) {
            return currentRefId;
        }
        if (preferredGlobalRefId != null) {
            return preferredGlobalRefId;
        }
        return configLookupPort.findGlobalDetailByHeaderAndCode(headerCode, fallbackGlobalCode)
                .map(ConfigLookupPort.ConfigDetailSummary::id)
                .orElse(currentRefId);
    }

    private ConfigDetail resolveOrCreateCatalogItem(
            String headerCode,
            String rawName,
            Map<String, ConfigDetail> cache
    ) {
        String key = normalizeKey(rawName);
        ConfigDetail existing = cache.get(key);
        if (existing != null) {
            return existing;
        }

        String code = toSlugCode(rawName);
        ConfigDetail byCode = cache.get(normalizeKey(code));
        if (byCode != null) {
            return byCode;
        }

        ConfigDetail created = manageConfigDetailUseCase.create(
                new ManageConfigDetailUseCase.CreateConfigDetailCommand(
                        headerCode,
                        false,
                        rawName.trim(),
                        code,
                        "Creado automáticamente desde importación CSV",
                        null,
                        Map.of()
                )
        );
        cache.put(key, created);
        cache.put(normalizeKey(created.code()), created);
        return created;
    }

    private Long resolveOptionalIva(String rawIva, List<ConfigDetail> ivaCatalog) {
        if (rawIva == null || rawIva.isBlank()) {
            return null;
        }
        String cleaned = rawIva.trim();
        String norm = normalizeKey(cleaned);

        for (ConfigDetail item : ivaCatalog) {
            if (normalizeKey(item.name()).equals(norm) || normalizeKey(item.code()).equals(norm)) {
                return item.id();
            }
        }

        String numericStr = cleaned.replace("%", "").replace(",", ".").trim();
        try {
            BigDecimal targetPct = new BigDecimal(numericStr);
            for (ConfigDetail item : ivaCatalog) {
                Object pctObj = item.attribute() != null ? item.attribute().get("porcentaje") : null;
                if (pctObj != null) {
                    BigDecimal itemPct = new BigDecimal(String.valueOf(pctObj));
                    if (itemPct.compareTo(targetPct) == 0) {
                        return item.id();
                    }
                }
            }
        } catch (NumberFormatException ignored) {
            // Fall through to error
        }

        throw new IllegalArgumentException("Alícuota IVA no encontrada en el catálogo: '" + cleaned + "'");
    }

    private RoundingRule parseOptionalRoundingRule(String rawRounding) {
        if (rawRounding == null || rawRounding.isBlank()) {
            return RoundingRule.none();
        }
        String norm = normalizeKey(rawRounding).replace(" ", "_").replace("-", "_");
        Optional<RoundingRule> classic = RoundingRule.fromClassicCode(norm);
        if (classic.isPresent()) {
            return classic.get();
        }

        // Soporte para códigos personalizados creados en UNIDADES_REDONDEO (ej. ARRIBA_50)
        try {
            GetCatalogueQuery.CatalogueResult roundingCatalog = getCatalogueQuery.getCatalogue("UNIDADES_REDONDEO", false);
            if (roundingCatalog != null && roundingCatalog.items() != null) {
                for (ConfigDetail item : roundingCatalog.items()) {
                    if (norm.equalsIgnoreCase(item.code()) || norm.equalsIgnoreCase(normalizeKey(item.name()).replace(" ", "_"))) {
                        Map<String, Object> attrs = item.attribute();
                        if (attrs != null && attrs.get("direccion") != null) {
                            RoundingRule.RoundingDirection dir = RoundingRule.RoundingDirection.valueOf(
                                    String.valueOf(attrs.get("direccion")).trim().toUpperCase(Locale.ROOT)
                            );
                            if (dir == RoundingRule.RoundingDirection.NINGUNO) {
                                return RoundingRule.none();
                            }
                            int multiplo = new BigDecimal(String.valueOf(attrs.get("multiplo"))).intValueExact();
                            return RoundingRule.of(dir, multiplo);
                        }
                    }
                }
            }
        } catch (RuntimeException ignored) {
            // Si no existe la cabecera o el formato es inválido, cae al error estándar
        }

        throw new IllegalArgumentException(
                "Valor de redondeo inválido: '" + rawRounding + "' (válidos: NINGUNO, ARRIBA_DECENA, ABAJO_DECENA, ARRIBA_CENTENA, ABAJO_CENTENA o código de UNIDADES_REDONDEO)"
        );
    }

    private BigDecimal extractSuggestedMargin(ConfigDetail categoria) {
        if (categoria.attribute() == null) {
            return BigDecimal.ZERO;
        }
        Object raw = categoria.attribute().get("utilidad_sugerida");
        if (raw == null) {
            return BigDecimal.ZERO;
        }
        try {
            BigDecimal margin = new BigDecimal(String.valueOf(raw));
            return margin.compareTo(BigDecimal.ZERO) >= 0 ? margin : BigDecimal.ZERO;
        } catch (NumberFormatException ex) {
            return BigDecimal.ZERO;
        }
    }

    private BigDecimal parseOptionalNonNegativeDecimal(String raw, String fieldName, char delimiter) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String cleaned = raw.trim().replace("$", "").replace(" ", "");
        if (delimiter == ';' && cleaned.contains(",") && !cleaned.contains(".")) {
            cleaned = cleaned.replace(",", ".");
        } else if (cleaned.contains(",") && !cleaned.contains(".")) {
            cleaned = cleaned.replace(",", ".");
        } else if (cleaned.contains(",") && cleaned.contains(".")) {
            // e.g. 1.234,56 -> remove thousand dot, replace decimal comma
            if (cleaned.lastIndexOf(',') > cleaned.lastIndexOf('.')) {
                cleaned = cleaned.replace(".", "").replace(",", ".");
            } else {
                cleaned = cleaned.replace(",", "");
            }
        }

        try {
            BigDecimal value = new BigDecimal(cleaned);
            if (value.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException(fieldName + " no puede ser negativo: " + raw);
            }
            return value.setScale(4, RoundingMode.HALF_UP);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(fieldName + " tiene un formato numérico inválido: '" + raw + "'");
        }
    }

    private String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("El campo obligatorio '" + fieldName + "' está vacío");
        }
        return value.trim();
    }

    private String getCell(List<String> values, Map<String, Integer> headerMap, String column) {
        Integer idx = headerMap.get(column);
        if (idx == null || idx >= values.size()) {
            return null;
        }
        String val = values.get(idx);
        if (val == null) {
            return null;
        }
        String trimmed = val.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private List<String> readLinesUtf8(InputStream inputStream) {
        List<String> result = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                result.add(line);
            }
        } catch (IOException ex) {
            throw new InventoryValidationException("INV_CSV_READ_ERROR", "No se pudo leer el archivo CSV: " + ex.getMessage());
        }
        return result;
    }

    private int findFirstNonBlankLine(List<String> lines) {
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i) != null && !stripBom(lines.get(i)).trim().isEmpty()) {
                return i;
            }
        }
        return -1;
    }

    private String stripBom(String line) {
        if (line != null && !line.isEmpty() && line.charAt(0) == '\uFEFF') {
            return line.substring(1);
        }
        return line;
    }

    static char detectDelimiter(String headerLine) {
        int commas = 0;
        int semicolons = 0;
        boolean inQuotes = false;
        for (int i = 0; i < headerLine.length(); i++) {
            char c = headerLine.charAt(i);
            if (c == '"') {
                inQuotes = !inQuotes;
            } else if (!inQuotes) {
                if (c == ',') commas++;
                else if (c == ';') semicolons++;
            }
        }
        return semicolons > commas ? ';' : ',';
    }

    static List<String> parseCsvLine(String line, char delimiter) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        current.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    current.append(c);
                }
            } else {
                if (c == '"') {
                    inQuotes = true;
                } else if (c == delimiter) {
                    fields.add(current.toString());
                    current.setLength(0);
                } else {
                    current.append(c);
                }
            }
        }
        fields.add(current.toString());
        return fields;
    }

    private String normalizeHeader(String raw) {
        if (raw == null) return "";
        return Normalizer.normalize(raw.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", "_");
    }

    private String normalizeKey(String raw) {
        if (raw == null) return "";
        return Normalizer.normalize(raw.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toUpperCase(Locale.ROOT);
    }

    private String toSlugCode(String name) {
        String slug = Normalizer.normalize(name.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
        if (slug.isEmpty()) {
            slug = "ITEM";
        }
        return slug.length() > 50 ? slug.substring(0, 50) : slug;
    }
}
