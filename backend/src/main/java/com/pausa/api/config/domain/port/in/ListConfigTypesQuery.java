package com.pausa.api.config.domain.port.in;

import com.pausa.api.config.domain.model.ConfigType;

import java.util.List;

public interface ListConfigTypesQuery {

    List<ConfigType> listAllTypes();
}
