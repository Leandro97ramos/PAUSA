package com.pausa.api.inventory.domain.port.out;

import com.pausa.api.inventory.domain.model.Element;

import java.util.Optional;

public interface ElementRepositoryPort {

    Optional<Element> findByCodigoBarras(String codigoBarras);

    boolean existsByCodigoBarrasAndIdNot(String codigoBarras, Long excludeId);

    Element save(Element element);
}
