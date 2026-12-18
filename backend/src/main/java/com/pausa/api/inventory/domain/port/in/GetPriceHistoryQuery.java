package com.pausa.api.inventory.domain.port.in;

import com.pausa.api.inventory.domain.model.PriceHistoryEntry;

import java.util.List;

public interface GetPriceHistoryQuery {

    List<PriceHistoryEntry> getHistory(Long productId);
}
