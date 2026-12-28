package com.pausa.api.config.domain.port.out;

import com.pausa.api.config.domain.model.ConfigDetail;

import java.util.List;
import java.util.Optional;

public interface ConfigDetailRepositoryPort {

    List<ConfigDetail> findCatalogueItems(Long headerId, Long companyId, boolean includeHidden);

    Optional<ConfigDetail> findDetailById(Long id);

    boolean existsActiveByHeaderAndCode(Long headerId, Long companyId, String code, Long excludeId);

    boolean existsByHeaderAndName(Long headerId, Long companyId, String name, Long excludeId);

    ConfigDetail save(ConfigDetail detail);
}
