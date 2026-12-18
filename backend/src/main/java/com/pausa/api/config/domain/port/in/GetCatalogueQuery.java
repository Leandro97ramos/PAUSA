package com.pausa.api.config.domain.port.in;

import com.pausa.api.config.domain.model.ConfigDetail;

import java.util.List;

public interface GetCatalogueQuery {

    record CatalogueResult(
            String tipo,
            List<ConfigDetail> items
    ) {
    }

    CatalogueResult getCatalogue(String headerCode, boolean includeHidden);
}
