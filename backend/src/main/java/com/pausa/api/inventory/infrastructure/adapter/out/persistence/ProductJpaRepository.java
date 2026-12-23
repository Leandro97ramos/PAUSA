package com.pausa.api.inventory.infrastructure.adapter.out.persistence;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ProductJpaRepository extends JpaRepository<ProductEntity, Long> {

    Optional<ProductEntity> findByIdAndCompanyId(Long id, Long companyId);

    boolean existsByElementoIdAndCompanyId(Long elementoId, Long companyId);

    @Query("""
            SELECT p FROM ProductEntity p
            JOIN p.elemento e
            WHERE p.companyId = :companyId
              AND (:includeHidden = TRUE OR p.visible = TRUE)
              AND (:query IS NULL OR :query = ''
                   OR LOWER(e.nombre) LIKE LOWER(CONCAT('%', :query, '%'))
                   OR LOWER(e.codigoBarras) LIKE LOWER(CONCAT('%', :query, '%')))
              AND (:categoriaId IS NULL OR e.categoriaId = :categoriaId)
              AND (:marcaId IS NULL OR e.marcaId = :marcaId)
              AND (:soloStockCritico = FALSE OR p.stockActual <= 0 OR p.stockActual <= p.stockMinimo)
            ORDER BY e.nombre ASC
            """)
    Page<ProductEntity> search(
            @Param("companyId") Long companyId,
            @Param("query") String query,
            @Param("categoriaId") Long categoriaId,
            @Param("marcaId") Long marcaId,
            @Param("soloStockCritico") boolean soloStockCritico,
            @Param("includeHidden") boolean includeHidden,
            Pageable pageable
    );

    @Query("""
            SELECT p FROM ProductEntity p
            JOIN p.elemento e
            WHERE p.companyId = :companyId
              AND p.visible = TRUE
              AND (:categoriaId IS NULL OR e.categoriaId = :categoriaId)
              AND (:marcaId IS NULL OR e.marcaId = :marcaId)
              AND (:hasIds = FALSE OR p.id IN :productIds)
            """)
    List<ProductEntity> findForBulkUpdate(
            @Param("companyId") Long companyId,
            @Param("categoriaId") Long categoriaId,
            @Param("marcaId") Long marcaId,
            @Param("hasIds") boolean hasIds,
            @Param("productIds") List<Long> productIds
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE ProductEntity p
            SET p.stockActual = p.stockActual - :cantidad,
                p.version = p.version + 1,
                p.ultimaVentaAt = :now,
                p.updatedAt = :now
            WHERE p.id = :productId
              AND p.companyId = :companyId
            """)
    int deductStockAtomically(
            @Param("productId") Long productId,
            @Param("companyId") Long companyId,
            @Param("cantidad") BigDecimal cantidad,
            @Param("now") Instant now
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE ProductEntity p
            SET p.stockActual = p.stockActual + :cantidad,
                p.version = p.version + 1,
                p.updatedAt = :now
            WHERE p.id = :productId
              AND p.companyId = :companyId
            """)
    int restoreStockAtomically(
            @Param("productId") Long productId,
            @Param("companyId") Long companyId,
            @Param("cantidad") BigDecimal cantidad,
            @Param("now") Instant now
    );
}
