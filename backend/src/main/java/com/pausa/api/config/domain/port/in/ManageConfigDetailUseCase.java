package com.pausa.api.config.domain.port.in;

import com.pausa.api.config.domain.model.ConfigDetail;

import java.util.Map;

public interface ManageConfigDetailUseCase {

    record CreateConfigDetailCommand(
            String headerCode,
            boolean global,
            String name,
            String code,
            String description,
            Long parentId,
            Map<String, Object> attribute
    ) {
    }

    record UpdateConfigDetailCommand(
            String name,
            String code,
            String description,
            Long parentId,
            Map<String, Object> attribute,
            Boolean visible
    ) {
    }

    ConfigDetail create(CreateConfigDetailCommand command);

    ConfigDetail update(Long id, UpdateConfigDetailCommand command);
}
