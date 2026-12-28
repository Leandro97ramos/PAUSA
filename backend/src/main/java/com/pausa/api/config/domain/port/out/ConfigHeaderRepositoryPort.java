package com.pausa.api.config.domain.port.out;

import com.pausa.api.config.domain.model.ConfigHeader;

import java.util.List;
import java.util.Optional;

public interface ConfigHeaderRepositoryPort {

    Optional<ConfigHeader> findByCode(String code);

    List<ConfigHeader> findAllVisible();

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByNameIgnoreCase(String name);

    ConfigHeader save(ConfigHeader header);
}
