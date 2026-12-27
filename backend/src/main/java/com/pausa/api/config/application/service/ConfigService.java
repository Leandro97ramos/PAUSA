package com.pausa.api.config.application.service;

import com.pausa.api.config.domain.exception.ConfigValidationException;
import com.pausa.api.config.domain.model.ConfigDetail;
import com.pausa.api.config.domain.model.ConfigHeader;
import com.pausa.api.config.domain.model.ConfigType;
import com.pausa.api.config.domain.port.in.GetCatalogueQuery;
import com.pausa.api.config.domain.port.in.ListConfigHeadersQuery;
import com.pausa.api.config.domain.port.in.ListConfigTypesQuery;
import com.pausa.api.config.domain.port.in.ManageConfigDetailUseCase;
import com.pausa.api.config.domain.port.in.ManageConfigHeaderUseCase;
import com.pausa.api.config.domain.port.out.ConfigDetailRepositoryPort;
import com.pausa.api.config.domain.port.out.ConfigHeaderRepositoryPort;
import com.pausa.api.config.domain.port.out.ConfigLookupPort;
import com.pausa.api.config.domain.port.out.ConfigTypeRepositoryPort;
import com.pausa.api.config.domain.port.out.ConfigValidationPort;
import com.pausa.api.shared.domain.exception.ConflictException;
import com.pausa.api.shared.domain.exception.ResourceNotFoundException;
import com.pausa.api.shared.domain.port.out.CurrentUserPort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@Service
@Transactional(readOnly = true)
public class ConfigService implements
        GetCatalogueQuery,
        ListConfigHeadersQuery,
        ListConfigTypesQuery,
        ManageConfigHeaderUseCase,
        ManageConfigDetailUseCase,
        ConfigValidationPort,
        ConfigLookupPort {

    private static final Map<String, Set<String>> PROTECTED_BUSINESS_ITEMS = Map.of(
            "METODOS_PAGO", Set.of("EFECTIVO", "FIADO"),
            "ESTADO_CREDITO", Set.of("ACTIVO", "SUSPENDIDO")
    );

    private static final Set<String> VALID_ROUNDING_DIRECTIONS = Set.of(
            "NINGUNO", "ARRIBA", "ABAJO", "CERCANO"
    );
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern NON_ALNUM = Pattern.compile("[^A-Z0-9]+");
    private static final Pattern EDGE_UNDERSCORES = Pattern.compile("^_+|_+$");

    private final ConfigTypeRepositoryPort typeRepository;
    private final ConfigHeaderRepositoryPort headerRepository;
    private final ConfigDetailRepositoryPort detailRepository;
    private final CurrentUserPort currentUserPort;

    public ConfigService(
            ConfigTypeRepositoryPort typeRepository,
            ConfigHeaderRepositoryPort headerRepository,
            ConfigDetailRepositoryPort detailRepository,
            CurrentUserPort currentUserPort
    ) {
        this.typeRepository = typeRepository;
        this.headerRepository = headerRepository;
        this.detailRepository = detailRepository;
        this.currentUserPort = currentUserPort;
    }

    @Override
    public List<ConfigType> listAllTypes() {
        return typeRepository.findAll();
    }

    @Override
    public List<ConfigHeader> listVisibleHeaders() {
        return headerRepository.findAllVisible();
    }

    @Override
    @Transactional
    public ConfigHeader createHeader(CreateConfigHeaderCommand command) {
        if (!currentUserPort.isAdmin()) {
            throw new AccessDeniedException("Solo usuarios ADMIN pueden crear cabeceras de configuración");
        }

        if (command.tipoId() == null) {
            throw new ConfigValidationException("CFG_INVALID_TYPE", "El tipo de configuración es obligatorio");
        }

        ConfigType type = typeRepository.findById(command.tipoId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "CFG_TYPE_NOT_FOUND",
                        "Tipo de configuración no encontrado: " + command.tipoId()
                ));

        String normalizedName = command.nombre() != null ? command.nombre().trim() : "";
        if (normalizedName.isEmpty()) {
            throw new ConfigValidationException("CFG_INVALID_HEADER_NAME", "El nombre de la cabecera es obligatorio");
        }

        String rawCode = (command.codigo() != null && !command.codigo().trim().isEmpty())
                ? command.codigo()
                : normalizedName;
        String normalizedCode = normalizeUpperSnakeCode(rawCode);
        if (normalizedCode.isEmpty()) {
            throw new ConfigValidationException(
                    "CFG_INVALID_HEADER_CODE",
                    "El código de la cabecera debe contener letras o números"
            );
        }

        if (headerRepository.existsByCodeIgnoreCase(normalizedCode)) {
            throw new ConflictException(
                    "CFG_DUPLICATE_HEADER_CODE",
                    "Ya existe una cabecera de configuración con código '" + normalizedCode + "'"
            );
        }

        if (headerRepository.existsByNameIgnoreCase(normalizedName)) {
            throw new ConflictException(
                    "CFG_DUPLICATE_HEADER_NAME",
                    "Ya existe una cabecera de configuración con el nombre '" + normalizedName + "'"
            );
        }

        ConfigHeader toSave = new ConfigHeader(
                null,
                type.id(),
                type.name(),
                type.catalogue(),
                normalizedName,
                normalizedCode,
                true,
                Instant.now()
        );
        return headerRepository.save(toSave);
    }

    @Override
    public CatalogueResult getCatalogue(String headerCode, boolean includeHidden) {
        String normalizedCode = headerCode.trim().toUpperCase(Locale.ROOT);
        ConfigHeader header = headerRepository.findByCode(normalizedCode)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "CFG_HEADER_NOT_FOUND",
                        "Cabecera de configuración no encontrada: " + normalizedCode
                ));

        Long companyId = currentUserPort.getCurrentCompanyId();
        List<ConfigDetail> items = detailRepository.findCatalogueItems(header.id(), companyId, includeHidden);
        return new CatalogueResult(header.code(), items);
    }

    @Override
    @Transactional
    public ConfigDetail create(CreateConfigDetailCommand command) {
        String headerCode = command.headerCode().trim().toUpperCase(Locale.ROOT);
        ConfigHeader header = headerRepository.findByCode(headerCode)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "CFG_HEADER_NOT_FOUND",
                        "Cabecera de configuración no encontrada: " + headerCode
                ));

        Long targetCompanyId = command.global() ? null : currentUserPort.getCurrentCompanyId();
        if (command.global() && !currentUserPort.isAdmin()) {
            throw new AccessDeniedException("Solo ADMIN puede crear parámetros globales");
        }

        String normalizedName = command.name() != null ? command.name().trim() : "";
        if (normalizedName.isEmpty()) {
            throw new ConfigValidationException(
                    "CFG_INVALID_NAME",
                    "El nombre del ítem es obligatorio"
            );
        }

        if (detailRepository.existsByHeaderAndName(header.id(), targetCompanyId, normalizedName, null)) {
            throw new ConflictException(
                    "CFG_DUPLICATE_NAME",
                    "Ya existe un ítem con el nombre '" + normalizedName + "' en la cabecera " + headerCode
            );
        }

        String normalizedCode = command.code().trim().toUpperCase(Locale.ROOT);
        if (detailRepository.existsActiveByHeaderAndCode(header.id(), targetCompanyId, normalizedCode, null)) {
            throw new ConflictException(
                    "CFG_DUPLICATE_CODE",
                    "Ya existe un ítem con código '" + normalizedCode + "' en la cabecera " + headerCode
            );
        }

        if (command.parentId() != null) {
            validateParentDetail(command.parentId(), header.id(), targetCompanyId, null);
        }

        Map<String, Object> validatedAttributes = validateAndNormalizeAttributes(
                header.code(),
                command.attribute() != null ? command.attribute() : Map.of()
        );

        ConfigDetail newDetail = new ConfigDetail(
                null,
                header.id(),
                header.code(),
                targetCompanyId,
                normalizedName,
                normalizedCode,
                command.description(),
                command.parentId(),
                false,
                validatedAttributes,
                true,
                Instant.now()
        );

        return detailRepository.save(newDetail);
    }

    @Override
    @Transactional
    public ConfigDetail update(Long id, UpdateConfigDetailCommand command) {
        ConfigDetail existing = detailRepository.findDetailById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "CFG_DETAIL_NOT_FOUND",
                        "Detalle de configuración no encontrado: " + id
                ));

        Long companyId = currentUserPort.getCurrentCompanyId();
        if (existing.companyId() == null) {
            if (!currentUserPort.isAdmin()) {
                throw new AccessDeniedException("Solo usuarios ADMIN pueden editar ítems globales");
            }
        } else if (!existing.companyId().equals(companyId)) {
            throw new AccessDeniedException("No tiene acceso a configuraciones de otra sucursal");
        }

        if (existing.systemParameter()) {
            if (!currentUserPort.isAdmin()) {
                throw new AccessDeniedException("Solo usuarios ADMIN pueden editar parámetros de sistema");
            }
            if (Boolean.FALSE.equals(command.visible())) {
                throw new ConfigValidationException(
                        "CFG_SYSTEM_PARAMETER_PROTECTED",
                        "Los parámetros de sistema no pueden desactivarse"
                );
            }
        }

        if (isProtectedBusinessItem(existing)) {
            if (command.code() != null && !existing.code().equalsIgnoreCase(command.code().trim())) {
                throw new ConfigValidationException(
                        "CFG_PROTECTED_ITEM_CODE",
                        "No se puede modificar el código del ítem crítico '" + existing.code() + "'"
                );
            }
            if (Boolean.FALSE.equals(command.visible())) {
                throw new ConfigValidationException(
                        "CFG_PROTECTED_ITEM_DEACTIVATE",
                        "No se puede desactivar el ítem crítico '" + existing.code() + "'"
                );
            }
        }

        String normalizedName = existing.name();
        if (command.name() != null) {
            normalizedName = command.name().trim();
            if (normalizedName.isEmpty()) {
                throw new ConfigValidationException(
                        "CFG_INVALID_NAME",
                        "El nombre del ítem no puede quedar vacío"
                );
            }
        }

        String normalizedCode = command.code() != null
                ? command.code().trim().toUpperCase(Locale.ROOT)
                : existing.code();
        boolean targetVisible = command.visible() != null ? command.visible() : existing.visible();

        if (targetVisible && command.name() != null
                && detailRepository.existsByHeaderAndName(
                        existing.configHeaderId(), existing.companyId(), normalizedName, existing.id())) {
            throw new ConflictException(
                    "CFG_DUPLICATE_NAME",
                    "Ya existe otro ítem con el nombre '" + normalizedName + "'"
            );
        }

        if (targetVisible && detailRepository.existsActiveByHeaderAndCode(
                existing.configHeaderId(), existing.companyId(), normalizedCode, existing.id())) {
            throw new ConflictException(
                    "CFG_DUPLICATE_CODE",
                    "Ya existe otro ítem activo con código '" + normalizedCode + "'"
            );
        }

        if (command.parentId() != null) {
            validateParentDetail(command.parentId(), existing.configHeaderId(), existing.companyId(), existing.id());
        }

        Map<String, Object> targetAttributes = command.attribute() != null
                ? validateAndNormalizeAttributes(existing.headerCode(), command.attribute())
                : existing.attribute();

        ConfigDetail updated = new ConfigDetail(
                existing.id(),
                existing.configHeaderId(),
                existing.headerCode(),
                existing.companyId(),
                normalizedName,
                normalizedCode,
                command.description() != null ? command.description() : existing.description(),
                command.parentId() != null ? command.parentId() : existing.parentId(),
                existing.systemParameter(),
                targetAttributes,
                targetVisible,
                existing.createdAt()
        );

        return detailRepository.save(updated);
    }

    @Override
    public void validateDetailBelongsToHeader(Long detailId, String expectedHeaderCode, Long companyId) {
        ConfigDetail detail = detailRepository.findDetailById(detailId)
                .orElseThrow(() -> new ConfigValidationException(
                        "CFG_DETAIL_NOT_FOUND",
                        "El parámetro de configuración ID " + detailId + " no existe"
                ));

        if (!detail.visible()) {
            throw new ConfigValidationException(
                    "CFG_DETAIL_INACTIVE",
                    "El parámetro de configuración '" + detail.name() + "' está desactivado"
            );
        }

        if (!expectedHeaderCode.equalsIgnoreCase(detail.headerCode())) {
            throw new ConfigValidationException(
                    "CFG_HEADER_MISMATCH",
                    "El parámetro ID " + detailId + " no pertenece a la cabecera esperada " + expectedHeaderCode
            );
        }

        if (detail.companyId() != null && !detail.companyId().equals(companyId)) {
            throw new ConfigValidationException(
                    "CFG_COMPANY_MISMATCH",
                    "El parámetro ID " + detailId + " no pertenece a la sucursal activa"
            );
        }
    }

    @Override
    public java.util.Optional<String> findDetailNameById(Long detailId) {
        if (detailId == null) {
            return java.util.Optional.empty();
        }
        return detailRepository.findDetailById(detailId).map(ConfigDetail::name);
    }

    @Override
    public java.util.Optional<ConfigDetailSummary> findDetailSummaryById(Long detailId) {
        if (detailId == null) {
            return java.util.Optional.empty();
        }
        return detailRepository.findDetailById(detailId)
                .map(d -> new ConfigDetailSummary(
                        d.id(),
                        d.headerCode(),
                        d.code(),
                        d.name(),
                        d.visible(),
                        d.attribute()
                ));
    }

    @Override
    public java.util.Optional<ConfigDetailSummary> findDetailByHeaderAndCode(
            String headerCode,
            String detailCode,
            Long companyId
    ) {
        if (headerCode == null || detailCode == null) {
            return java.util.Optional.empty();
        }
        return headerRepository.findByCode(headerCode.trim().toUpperCase(Locale.ROOT))
                .flatMap(header -> detailRepository.findCatalogueItems(header.id(), companyId, true).stream()
                        .filter(d -> d.visible() && detailCode.trim().equalsIgnoreCase(d.code()))
                        .sorted((a, b) -> {
                            // Prefer company-specific override over global item
                            if (a.companyId() != null && b.companyId() == null) return -1;
                            if (a.companyId() == null && b.companyId() != null) return 1;
                            return 0;
                        })
                        .findFirst()
                        .map(d -> new ConfigDetailSummary(
                                d.id(),
                                header.code(),
                                d.code(),
                                d.name(),
                                d.visible(),
                                d.attribute()
                        )));
    }

    @Override
    public boolean isGlobalDetail(Long detailId) {
        if (detailId == null) {
            return false;
        }
        return detailRepository.findDetailById(detailId)
                .map(d -> d.companyId() == null)
                .orElse(false);
    }

    @Override
    public boolean isOwnedByOtherCompany(Long detailId, Long companyId) {
        if (detailId == null) {
            return false;
        }
        return detailRepository.findDetailById(detailId)
                .map(d -> d.companyId() != null && !d.companyId().equals(companyId))
                .orElse(false);
    }

    @Override
    public java.util.Optional<ConfigDetailSummary> findGlobalDetailByHeaderAndCode(
            String headerCode,
            String detailCode
    ) {
        if (headerCode == null || detailCode == null) {
            return java.util.Optional.empty();
        }
        return headerRepository.findByCode(headerCode.trim().toUpperCase(Locale.ROOT))
                .flatMap(header -> detailRepository.findCatalogueItems(header.id(), null, false).stream()
                        .filter(d -> d.companyId() == null && d.visible() && detailCode.trim().equalsIgnoreCase(d.code()))
                        .findFirst()
                        .map(d -> new ConfigDetailSummary(
                                d.id(),
                                header.code(),
                                d.code(),
                                d.name(),
                                d.visible(),
                                d.attribute()
                        )));
    }

    private void validateParentDetail(Long parentId, Long expectedHeaderId, Long targetCompanyId, Long selfId) {
        if (selfId != null && selfId.equals(parentId)) {
            throw new ConfigValidationException(
                    "CFG_INVALID_PARENT",
                    "Un ítem no puede ser padre de sí mismo"
            );
        }

        ConfigDetail parent = detailRepository.findDetailById(parentId)
                .orElseThrow(() -> new ConfigValidationException(
                        "CFG_PARENT_NOT_FOUND",
                        "El ítem padre ID " + parentId + " no existe"
                ));

        if (!parent.visible()) {
            throw new ConfigValidationException(
                    "CFG_PARENT_INACTIVE",
                    "El ítem padre '" + parent.name() + "' está desactivado"
            );
        }

        if (!expectedHeaderId.equals(parent.configHeaderId())) {
            throw new ConfigValidationException(
                    "CFG_PARENT_HEADER_MISMATCH",
                    "El ítem padre ID " + parentId + " no pertenece a la misma cabecera"
            );
        }

        if (targetCompanyId == null) {
            if (parent.companyId() != null) {
                throw new ConfigValidationException(
                        "CFG_COMPANY_MISMATCH",
                        "Un ítem global no puede referenciar un padre privado de sucursal"
                );
            }
        } else if (parent.companyId() != null && !parent.companyId().equals(targetCompanyId)) {
            throw new AccessDeniedException("El ítem padre pertenece a otra sucursal");
        }
    }

    private Map<String, Object> validateAndNormalizeAttributes(String headerCode, Map<String, Object> rawAttrs) {
        Map<String, Object> attrs = rawAttrs != null ? new LinkedHashMap<>(rawAttrs) : new LinkedHashMap<>();
        if (headerCode == null) {
            return attrs;
        }

        switch (headerCode.toUpperCase(Locale.ROOT)) {
            case "ALICUOTAS_IVA" -> {
                BigDecimal porcentaje = parseRequiredBigDecimal(
                        attrs.get("porcentaje"),
                        "CFG_INVALID_IVA_PERCENTAGE",
                        "El atributo 'porcentaje' de Alícuota de IVA es obligatorio y debe ser numérico"
                );
                if (porcentaje.compareTo(BigDecimal.ZERO) < 0 || porcentaje.compareTo(HUNDRED) > 0) {
                    throw new ConfigValidationException(
                            "CFG_INVALID_IVA_PERCENTAGE",
                            "El porcentaje de IVA debe estar entre 0 y 100"
                    );
                }
                attrs.put("porcentaje", porcentaje);
            }
            case "UNIDADES_REDONDEO" -> {
                Object rawDir = attrs.get("direccion");
                String direccion = rawDir != null ? String.valueOf(rawDir).trim().toUpperCase(Locale.ROOT) : "";
                if (!VALID_ROUNDING_DIRECTIONS.contains(direccion)) {
                    throw new ConfigValidationException(
                            "CFG_INVALID_ROUNDING_DIRECTION",
                            "La dirección de redondeo debe ser NINGUNO, ARRIBA, ABAJO o CERCANO"
                    );
                }
                if ("NINGUNO".equals(direccion)) {
                    Object rawMultiplo = attrs.get("multiplo");
                    if (rawMultiplo != null && !String.valueOf(rawMultiplo).trim().isEmpty()) {
                        int m = parsePositiveInteger(
                                rawMultiplo,
                                "CFG_INVALID_ROUNDING_MULTIPLE",
                                "Para dirección NINGUNO, el múltiplo debe ser 1"
                        );
                        if (m != 1) {
                            throw new ConfigValidationException(
                                    "CFG_INVALID_ROUNDING_MULTIPLE",
                                    "Para dirección NINGUNO, el múltiplo debe ser 1"
                            );
                        }
                    }
                    attrs.put("direccion", "NINGUNO");
                    attrs.put("multiplo", 1);
                } else {
                    int multiplo = parsePositiveInteger(
                            attrs.get("multiplo"),
                            "CFG_INVALID_ROUNDING_MULTIPLE",
                            "El atributo 'multiplo' de redondeo debe ser un entero mayor a 0"
                    );
                    attrs.put("direccion", direccion);
                    attrs.put("multiplo", multiplo);
                }
            }
            case "BILLETES_RAPIDOS" -> {
                int valor = parsePositiveInteger(
                        attrs.get("valor"),
                        "CFG_INVALID_BILL_VALUE",
                        "El atributo 'valor' del billete rápido debe ser un entero mayor a 0"
                );
                attrs.put("valor", valor);
            }
            case "CATEGORIAS" -> {
                validateOptionalNonNegativeDecimal(attrs, "iva_default", "IVA default");
                validateOptionalNonNegativeDecimal(attrs, "utilidad_sugerida", "Utilidad sugerida");
            }
            default -> {
                // Sin validación específica de esquema JSONB
            }
        }
        return attrs;
    }

    private BigDecimal parseRequiredBigDecimal(Object raw, String errorCode, String errorMessage) {
        if (raw == null || String.valueOf(raw).trim().isEmpty()) {
            throw new ConfigValidationException(errorCode, errorMessage);
        }
        try {
            return new BigDecimal(String.valueOf(raw).trim());
        } catch (NumberFormatException ex) {
            throw new ConfigValidationException(errorCode, errorMessage);
        }
    }

    private int parsePositiveInteger(Object raw, String errorCode, String errorMessage) {
        BigDecimal bd = parseRequiredBigDecimal(raw, errorCode, errorMessage);
        try {
            int intVal = bd.intValueExact();
            if (intVal <= 0) {
                throw new ConfigValidationException(errorCode, errorMessage);
            }
            return intVal;
        } catch (ArithmeticException ex) {
            throw new ConfigValidationException(errorCode, errorMessage);
        }
    }

    private void validateOptionalNonNegativeDecimal(Map<String, Object> attrs, String key, String label) {
        if (!attrs.containsKey(key) || attrs.get(key) == null || String.valueOf(attrs.get(key)).trim().isEmpty()) {
            return;
        }
        BigDecimal value = parseRequiredBigDecimal(
                attrs.get(key),
                "CFG_INVALID_CATEGORY_ATTRIBUTE",
                "El campo '" + label + "' debe ser un número mayor o igual a 0"
        );
        if (value.compareTo(BigDecimal.ZERO) < 0) {
            throw new ConfigValidationException(
                    "CFG_INVALID_CATEGORY_ATTRIBUTE",
                    "El campo '" + label + "' no puede ser negativo"
            );
        }
        attrs.put(key, value);
    }

    private boolean isProtectedBusinessItem(ConfigDetail detail) {
        if (detail.headerCode() == null || detail.code() == null) {
            return false;
        }
        Set<String> protectedCodes = PROTECTED_BUSINESS_ITEMS.get(detail.headerCode().toUpperCase(Locale.ROOT));
        return protectedCodes != null && protectedCodes.contains(detail.code().toUpperCase(Locale.ROOT));
    }

    static String normalizeUpperSnakeCode(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String decomposed = Normalizer.normalize(raw.trim(), Normalizer.Form.NFD);
        String ascii = COMBINING_MARKS.matcher(decomposed).replaceAll("").toUpperCase(Locale.ROOT);
        String underscored = NON_ALNUM.matcher(ascii).replaceAll("_");
        String trimmed = EDGE_UNDERSCORES.matcher(underscored).replaceAll("");
        return trimmed.length() > 50 ? trimmed.substring(0, 50) : trimmed;
    }
}
