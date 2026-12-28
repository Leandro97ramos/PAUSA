package com.pausa.api.config.domain.port.in;

import com.pausa.api.config.domain.model.ConfigHeader;

public interface ManageConfigHeaderUseCase {

    record CreateConfigHeaderCommand(
            Long tipoId,
            String nombre,
            String codigo
    ) {
    }

    ConfigHeader createHeader(CreateConfigHeaderCommand command);
}
