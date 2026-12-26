package com.pausa.api.config.domain.port.out;

import com.pausa.api.config.domain.model.ConfigType;

import java.util.List;
import java.util.Optional;

public interface ConfigTypeRepositoryPort {

    List<ConfigType> findAll();

    Optional<ConfigType> findById(Long id);
}
