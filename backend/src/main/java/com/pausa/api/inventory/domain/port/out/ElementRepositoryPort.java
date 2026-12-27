package com.pausa.api.inventory.domain.port.out;

import com.pausa.api.inventory.domain.model.Element;

import java.util.List;
import java.util.Optional;

public interface ElementRepositoryPort {

    Optional<Element> findByCodigoBarras(String codigoBarras);

    boolean existsByCodigoBarras(String codigoBarras);

    boolean existsByCodigoBarrasAndIdNot(String codigoBarras, Long excludeId);

    List<String> findCodigoBarrasByPrefix(String prefix);

    Element save(Element element);
}
