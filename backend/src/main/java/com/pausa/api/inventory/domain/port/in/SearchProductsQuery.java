package com.pausa.api.inventory.domain.port.in;

import com.pausa.api.inventory.domain.model.Product;

import java.util.List;

public interface SearchProductsQuery {

    record SearchFilter(
            String query,
            Long categoriaConfigId,
            Long marcaConfigId,
            boolean soloStockCritico,
            boolean includeHidden
    ) {
    }

    record PagedResult<T>(
            List<T> items,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {
    }

    PagedResult<Product> search(SearchFilter filter, int page, int size);

    Product getById(Long productId);
}
