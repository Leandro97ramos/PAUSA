package com.pausa.api.inventory.domain.port.out;

import com.pausa.api.inventory.domain.model.PriceHistoryEntry;

import java.util.List;

public interface PriceHistoryRepositoryPort {

    PriceHistoryEntry save(PriceHistoryEntry entry);

    List<PriceHistoryEntry> findByProductIdOrderByFechaDesc(Long productId);
}
