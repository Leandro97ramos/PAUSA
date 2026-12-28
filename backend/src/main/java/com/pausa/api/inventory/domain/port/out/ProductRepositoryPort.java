package com.pausa.api.inventory.domain.port.out;

import com.pausa.api.inventory.domain.model.Product;
import com.pausa.api.inventory.domain.port.in.SearchProductsQuery;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ProductRepositoryPort {

    Optional<Product> findByIdAndCompanyId(Long id, Long companyId);

    boolean existsByElementoIdAndCompanyId(Long elementoId, Long companyId);

    boolean existsByElementoIdAndCompanyIdNot(Long elementoId, Long companyId);

    void addStockAtomically(Long productId, Long companyId, BigDecimal cantidad, Instant now);

    SearchProductsQuery.PagedResult<Product> search(
            Long companyId,
            SearchProductsQuery.SearchFilter filter,
            int page,
            int size
    );

    List<Product> findForBulkUpdate(
            Long companyId,
            Long categoriaConfigId,
            Long marcaConfigId,
            List<Long> productIds
    );

    Product save(Product product);
}
