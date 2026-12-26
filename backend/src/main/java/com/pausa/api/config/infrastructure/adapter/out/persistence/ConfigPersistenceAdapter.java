package com.pausa.api.config.infrastructure.adapter.out.persistence;

import com.pausa.api.config.domain.model.ConfigDetail;
import com.pausa.api.config.domain.model.ConfigHeader;
import com.pausa.api.config.domain.model.ConfigType;
import com.pausa.api.config.domain.port.out.ConfigDetailRepositoryPort;
import com.pausa.api.config.domain.port.out.ConfigHeaderRepositoryPort;
import com.pausa.api.config.domain.port.out.ConfigTypeRepositoryPort;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
public class ConfigPersistenceAdapter implements
        ConfigTypeRepositoryPort,
        ConfigHeaderRepositoryPort,
        ConfigDetailRepositoryPort {

    private final ConfigTypeJpaRepository typeRepository;
    private final ConfigHeaderJpaRepository headerRepository;
    private final ConfigDetailJpaRepository detailRepository;

    public ConfigPersistenceAdapter(
            ConfigTypeJpaRepository typeRepository,
            ConfigHeaderJpaRepository headerRepository,
            ConfigDetailJpaRepository detailRepository
    ) {
        this.typeRepository = typeRepository;
        this.headerRepository = headerRepository;
        this.detailRepository = detailRepository;
    }

    @Override
    public List<ConfigType> findAll() {
        return typeRepository.findAllByOrderByIdAsc().stream()
                .map(this::toTypeDomain)
                .toList();
    }

    @Override
    public Optional<ConfigType> findById(Long id) {
        return typeRepository.findById(id).map(this::toTypeDomain);
    }

    @Override
    public Optional<ConfigHeader> findByCode(String code) {
        return headerRepository.findByCodeIgnoreCase(code).map(this::toHeaderDomain);
    }

    @Override
    public List<ConfigHeader> findAllVisible() {
        return headerRepository.findAllByVisibleTrueOrderByIdAsc().stream()
                .map(this::toHeaderDomain)
                .toList();
    }

    @Override
    public boolean existsByCodeIgnoreCase(String code) {
        return headerRepository.existsByCodeIgnoreCase(code);
    }

    @Override
    public boolean existsByNameIgnoreCase(String name) {
        return headerRepository.existsByNameIgnoreCaseTrimmed(name);
    }

    @Override
    public ConfigHeader save(ConfigHeader header) {
        ConfigHeaderEntity entity = new ConfigHeaderEntity(
                header.configTypeId(),
                header.name(),
                header.code(),
                header.visible()
        );
        ConfigHeaderEntity saved = headerRepository.save(entity);
        return new ConfigHeader(
                saved.getId(),
                saved.getConfigTypeId(),
                header.tipoNombre(),
                header.esCatalogo(),
                saved.getName(),
                saved.getCode(),
                saved.isVisible(),
                saved.getCreatedAt()
        );
    }

    @Override
    public List<ConfigDetail> findCatalogueItems(Long headerId, Long companyId, boolean includeHidden) {
        return detailRepository.findCatalogueItems(headerId, companyId, includeHidden).stream()
                .map(this::toDetailDomain)
                .toList();
    }

    @Override
    public Optional<ConfigDetail> findDetailById(Long id) {
        return detailRepository.findById(id).map(entity -> {
            String headerCode = headerRepository.findById(entity.getConfigHeaderId())
                    .map(ConfigHeaderEntity::getCode)
                    .orElse(null);
            return toDetailDomain(entity, headerCode);
        });
    }

    @Override
    public boolean existsActiveByHeaderAndCode(Long headerId, Long companyId, String code, Long excludeId) {
        long safeExcludeId = excludeId != null ? excludeId : -1L;
        if (companyId == null) {
            return detailRepository.existsGlobalByHeaderAndCode(headerId, code, safeExcludeId);
        }
        return detailRepository.existsByHeaderAndCodeForCompany(headerId, companyId, code, safeExcludeId);
    }

    @Override
    public boolean existsByHeaderAndName(Long headerId, Long companyId, String name, Long excludeId) {
        long safeExcludeId = excludeId != null ? excludeId : -1L;
        if (companyId == null) {
            return detailRepository.existsGlobalByHeaderAndName(headerId, name, safeExcludeId);
        }
        return detailRepository.existsByHeaderAndNameForCompany(headerId, companyId, name, safeExcludeId);
    }

    @Override
    public ConfigDetail save(ConfigDetail detail) {
        ConfigDetailEntity entity = detail.id() != null
                ? detailRepository.findById(detail.id()).orElseGet(ConfigDetailEntity::new)
                : new ConfigDetailEntity();

        entity.setConfigHeaderId(detail.configHeaderId());
        entity.setCompanyId(detail.companyId());
        entity.setName(detail.name());
        entity.setCode(detail.code());
        entity.setDescription(detail.description());
        entity.setParentId(detail.parentId());
        entity.setSystemParameter(detail.systemParameter());
        entity.setAttribute(detail.attribute());
        entity.setVisible(detail.visible());

        ConfigDetailEntity saved = detailRepository.save(entity);
        return toDetailDomain(saved, detail.headerCode());
    }

    private ConfigType toTypeDomain(ConfigTypeEntity e) {
        return new ConfigType(
                e.getId(),
                e.getName(),
                e.isCatalogue(),
                e.getCreatedAt()
        );
    }

    private ConfigHeader toHeaderDomain(ConfigHeaderEntity e) {
        ConfigTypeEntity type = e.getConfigType();
        String tipoNombre = type != null ? type.getName() : null;
        boolean esCatalogo = type == null || type.isCatalogue();
        return new ConfigHeader(
                e.getId(),
                e.getConfigTypeId(),
                tipoNombre,
                esCatalogo,
                e.getName(),
                e.getCode(),
                e.isVisible(),
                e.getCreatedAt()
        );
    }

    private ConfigDetail toDetailDomain(ConfigDetailEntity e) {
        String headerCode = e.getHeader() != null ? e.getHeader().getCode() : null;
        return toDetailDomain(e, headerCode);
    }

    private ConfigDetail toDetailDomain(ConfigDetailEntity e, String headerCode) {
        return new ConfigDetail(
                e.getId(),
                e.getConfigHeaderId(),
                headerCode,
                e.getCompanyId(),
                e.getName(),
                e.getCode(),
                e.getDescription(),
                e.getParentId(),
                e.isSystemParameter(),
                e.getAttribute() != null ? e.getAttribute() : Map.of(),
                e.isVisible(),
                e.getCreatedAt()
        );
    }
}
