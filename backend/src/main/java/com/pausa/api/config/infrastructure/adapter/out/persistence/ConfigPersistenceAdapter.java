package com.pausa.api.config.infrastructure.adapter.out.persistence;

import com.pausa.api.config.domain.model.ConfigDetail;
import com.pausa.api.config.domain.model.ConfigHeader;
import com.pausa.api.config.domain.port.out.ConfigDetailRepositoryPort;
import com.pausa.api.config.domain.port.out.ConfigHeaderRepositoryPort;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
public class ConfigPersistenceAdapter implements ConfigHeaderRepositoryPort, ConfigDetailRepositoryPort {

    private final ConfigHeaderJpaRepository headerRepository;
    private final ConfigDetailJpaRepository detailRepository;

    public ConfigPersistenceAdapter(
            ConfigHeaderJpaRepository headerRepository,
            ConfigDetailJpaRepository detailRepository
    ) {
        this.headerRepository = headerRepository;
        this.detailRepository = detailRepository;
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
    public List<ConfigDetail> findCatalogueItems(Long headerId, Long companyId, boolean includeHidden) {
        return detailRepository.findCatalogueItems(headerId, companyId, includeHidden).stream()
                .map(this::toDetailDomain)
                .toList();
    }

    @Override
    public Optional<ConfigDetail> findById(Long id) {
        return detailRepository.findById(id).map(entity -> {
            String headerCode = headerRepository.findById(entity.getConfigHeaderId())
                    .map(ConfigHeaderEntity::getCode)
                    .orElse(null);
            return toDetailDomain(entity, headerCode);
        });
    }

    @Override
    public boolean existsActiveByHeaderAndCode(Long headerId, Long companyId, String code, Long excludeId) {
        return detailRepository.existsByHeaderAndScopeAndCode(headerId, companyId, code, excludeId);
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

    private ConfigHeader toHeaderDomain(ConfigHeaderEntity e) {
        return new ConfigHeader(
                e.getId(),
                e.getConfigTypeId(),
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
