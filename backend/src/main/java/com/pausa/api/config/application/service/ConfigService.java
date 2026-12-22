package com.pausa.api.config.application.service;

import com.pausa.api.config.domain.exception.ConfigValidationException;
import com.pausa.api.config.domain.model.ConfigDetail;
import com.pausa.api.config.domain.model.ConfigHeader;
import com.pausa.api.config.domain.port.in.GetCatalogueQuery;
import com.pausa.api.config.domain.port.in.ListConfigHeadersQuery;
import com.pausa.api.config.domain.port.in.ManageConfigDetailUseCase;
import com.pausa.api.config.domain.port.out.ConfigDetailRepositoryPort;
import com.pausa.api.config.domain.port.out.ConfigHeaderRepositoryPort;
import com.pausa.api.config.domain.port.out.ConfigLookupPort;
import com.pausa.api.config.domain.port.out.ConfigValidationPort;
import com.pausa.api.shared.domain.exception.ConflictException;
import com.pausa.api.shared.domain.exception.ResourceNotFoundException;
import com.pausa.api.shared.domain.port.out.CurrentUserPort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class ConfigService implements
        GetCatalogueQuery,
        ListConfigHeadersQuery,
        ManageConfigDetailUseCase,
        ConfigValidationPort,
        ConfigLookupPort {

    private final ConfigHeaderRepositoryPort headerRepository;
    private final ConfigDetailRepositoryPort detailRepository;
    private final CurrentUserPort currentUserPort;

    public ConfigService(
            ConfigHeaderRepositoryPort headerRepository,
            ConfigDetailRepositoryPort detailRepository,
            CurrentUserPort currentUserPort
    ) {
        this.headerRepository = headerRepository;
        this.detailRepository = detailRepository;
        this.currentUserPort = currentUserPort;
    }

    @Override
    public List<ConfigHeader> listVisibleHeaders() {
        return headerRepository.findAllVisible();
    }

    @Override
    public CatalogueResult getCatalogue(String headerCode, boolean includeHidden) {
        String normalizedCode = headerCode.trim().toUpperCase();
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
        String headerCode = command.headerCode().trim().toUpperCase();
        ConfigHeader header = headerRepository.findByCode(headerCode)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "CFG_HEADER_NOT_FOUND",
                        "Cabecera de configuración no encontrada: " + headerCode
                ));

        Long targetCompanyId = command.global() ? null : currentUserPort.getCurrentCompanyId();
        if (command.global() && !currentUserPort.isAdmin()) {
            throw new AccessDeniedException("Solo ADMIN puede crear parámetros globales");
        }

        String normalizedCode = command.code().trim().toUpperCase();
        if (detailRepository.existsActiveByHeaderAndCode(header.id(), targetCompanyId, normalizedCode, null)) {
            throw new ConflictException(
                    "CFG_DUPLICATE_CODE",
                    "Ya existe un ítem con código '" + normalizedCode + "' en la cabecera " + headerCode
            );
        }

        ConfigDetail newDetail = new ConfigDetail(
                null,
                header.id(),
                header.code(),
                targetCompanyId,
                command.name().trim(),
                normalizedCode,
                command.description(),
                command.parentId(),
                false,
                command.attribute() != null ? command.attribute() : Map.of(),
                true,
                Instant.now()
        );

        return detailRepository.save(newDetail);
    }

    @Override
    @Transactional
    public ConfigDetail update(Long id, UpdateConfigDetailCommand command) {
        ConfigDetail existing = detailRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "CFG_DETAIL_NOT_FOUND",
                        "Detalle de configuración no encontrado: " + id
                ));

        Long companyId = currentUserPort.getCurrentCompanyId();
        if (existing.companyId() != null && !existing.companyId().equals(companyId)) {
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

        String normalizedCode = command.code() != null ? command.code().trim().toUpperCase() : existing.code();
        boolean targetVisible = command.visible() != null ? command.visible() : existing.visible();

        if (targetVisible && detailRepository.existsActiveByHeaderAndCode(
                existing.configHeaderId(), existing.companyId(), normalizedCode, existing.id())) {
            throw new ConflictException(
                    "CFG_DUPLICATE_CODE",
                    "Ya existe otro ítem activo con código '" + normalizedCode + "'"
            );
        }

        ConfigDetail updated = new ConfigDetail(
                existing.id(),
                existing.configHeaderId(),
                existing.headerCode(),
                existing.companyId(),
                command.name() != null ? command.name().trim() : existing.name(),
                normalizedCode,
                command.description() != null ? command.description() : existing.description(),
                command.parentId() != null ? command.parentId() : existing.parentId(),
                existing.systemParameter(),
                command.attribute() != null ? command.attribute() : existing.attribute(),
                targetVisible,
                existing.createdAt()
        );

        return detailRepository.save(updated);
    }

    @Override
    public void validateDetailBelongsToHeader(Long detailId, String expectedHeaderCode, Long companyId) {
        ConfigDetail detail = detailRepository.findById(detailId)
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
        return detailRepository.findById(detailId).map(ConfigDetail::name);
    }

    @Override
    public java.util.Optional<ConfigDetailSummary> findDetailSummaryById(Long detailId) {
        if (detailId == null) {
            return java.util.Optional.empty();
        }
        return detailRepository.findById(detailId)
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
        return headerRepository.findByCode(headerCode.trim().toUpperCase())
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
}
