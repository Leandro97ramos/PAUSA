package com.pausa.api.inventory.infrastructure.adapter.out.persistence;

import com.pausa.api.inventory.domain.model.*;
import com.pausa.api.inventory.domain.port.in.SearchProductsQuery;
import com.pausa.api.inventory.domain.port.out.ElementRepositoryPort;
import com.pausa.api.inventory.domain.port.out.PriceHistoryRepositoryPort;
import com.pausa.api.inventory.domain.port.out.ProductRepositoryPort;
import com.pausa.api.shared.domain.exception.ResourceNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Component
public class InventoryPersistenceAdapter implements
        ElementRepositoryPort,
        ProductRepositoryPort,
        PriceHistoryRepositoryPort {

    private final ElementJpaRepository elementRepository;
    private final ProductJpaRepository productRepository;
    private final PriceHistoryJpaRepository priceHistoryRepository;

    public InventoryPersistenceAdapter(
            ElementJpaRepository elementRepository,
            ProductJpaRepository productRepository,
            PriceHistoryJpaRepository priceHistoryRepository
    ) {
        this.elementRepository = elementRepository;
        this.productRepository = productRepository;
        this.priceHistoryRepository = priceHistoryRepository;
    }

    @Override
    public Optional<Element> findByCodigoBarras(String codigoBarras) {
        return elementRepository.findByCodigoBarras(codigoBarras).map(this::toElementDomain);
    }

    @Override
    public boolean existsByCodigoBarras(String codigoBarras) {
        return elementRepository.existsByCodigoBarras(codigoBarras);
    }

    @Override
    public boolean existsByCodigoBarrasAndIdNot(String codigoBarras, Long excludeId) {
        return elementRepository.existsByCodigoBarrasAndIdNot(codigoBarras, excludeId);
    }

    @Override
    public List<String> findCodigoBarrasByPrefix(String prefix) {
        return elementRepository.findCodigoBarrasByPrefix(prefix);
    }

    @Override
    public Element save(Element element) {
        ElementEntity entity = element.id() != null
                ? elementRepository.findById(element.id()).orElseGet(ElementEntity::new)
                : new ElementEntity();

        entity.setCodigoBarras(element.codigoBarras());
        entity.setNombre(element.nombre());
        entity.setDescripcion(element.descripcion());
        entity.setMarcaId(element.marcaConfigId());
        entity.setCategoriaId(element.categoriaConfigId());
        entity.setUnidadMedidaId(element.unidadConfigId());
        entity.setImagenUrl(element.imagenUrl());

        return toElementDomain(elementRepository.save(entity));
    }

    @Override
    public Optional<Product> findByIdAndCompanyId(Long id, Long companyId) {
        return productRepository.findByIdAndCompanyId(id, companyId).map(this::toProductDomain);
    }

    @Override
    public boolean existsByElementoIdAndCompanyId(Long elementoId, Long companyId) {
        return productRepository.existsByElementoIdAndCompanyId(elementoId, companyId);
    }

    @Override
    public boolean existsByElementoIdAndCompanyIdNot(Long elementoId, Long companyId) {
        return productRepository.existsByElementoIdAndCompanyIdNot(elementoId, companyId);
    }

    @Override
    public void addStockAtomically(Long productId, Long companyId, BigDecimal cantidad, Instant now) {
        int updated = productRepository.restoreStockAtomically(productId, companyId, cantidad, now);
        if (updated == 0) {
            throw new ResourceNotFoundException(
                    "INV_PRODUCT_NOT_FOUND",
                    "Producto no encontrado: " + productId
            );
        }
    }

    @Override
    public SearchProductsQuery.PagedResult<Product> search(
            Long companyId,
            SearchProductsQuery.SearchFilter filter,
            int page,
            int size
    ) {
        Page<ProductEntity> result = productRepository.findAll(
                ProductSearchSpecification.build(companyId, filter),
                PageRequest.of(page, size)
        );
        List<Product> items = result.getContent().stream().map(this::toProductDomain).toList();
        return new SearchProductsQuery.PagedResult<>(
                items,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    @Override
    public List<Product> findForBulkUpdate(
            Long companyId,
            Long categoriaConfigId,
            Long marcaConfigId,
            List<Long> productIds
    ) {
        boolean hasIds = productIds != null && !productIds.isEmpty();
        List<Long> safeIds = hasIds ? productIds : List.of(-1L);
        return productRepository.findForBulkUpdate(companyId, categoriaConfigId, marcaConfigId, hasIds, safeIds)
                .stream()
                .map(this::toProductDomain)
                .toList();
    }

    @Override
    public Product save(Product product) {
        ProductEntity entity = product.id() != null
                ? productRepository.findById(product.id()).orElseGet(ProductEntity::new)
                : new ProductEntity();

        ElementEntity elementRef = elementRepository.getReferenceById(product.element().id());
        entity.setElemento(elementRef);
        entity.setCompanyId(product.companyId());
        entity.setProveedorId(product.proveedorId());
        entity.setIvaConfigId(product.ivaConfigId());
        entity.setPrecioCosto(product.precioCosto());
        entity.setStockActual(product.stockActual());
        entity.setStockMinimo(product.stockMinimo());
        entity.setStockIdeal(product.stockIdeal());
        entity.setUbicacion(product.ubicacion());
        entity.setVisible(product.visible());
        if (product.id() != null && product.version() != null) {
            entity.setVersion(product.version());
        }
        entity.setPrecioActualizadoAt(product.precioActualizadoAt());
        entity.setUltimaVentaAt(product.ultimaVentaAt());
        entity.setUpdatedAt(product.updatedAt());

        Map<Integer, ProductPriceEntity> existingByLista = new HashMap<>();
        for (ProductPriceEntity existing : entity.getListasPrecios()) {
            existingByLista.put(existing.getNroLista(), existing);
        }

        Set<Integer> incomingListas = new HashSet<>();
        if (product.listasPrecios() != null) {
            for (ProductPrice price : product.listasPrecios()) {
                incomingListas.add(price.nroLista());
                ProductPriceEntity pe = existingByLista.get(price.nroLista());
                if (pe == null) {
                    pe = new ProductPriceEntity();
                    pe.setProducto(entity);
                    pe.setNroLista(price.nroLista());
                    entity.getListasPrecios().add(pe);
                }
                pe.setMargenUtilidad(price.margenUtilidad());
                pe.setPrecioFinal(price.precioFinal());
            }
        }
        entity.getListasPrecios().removeIf(existing -> !incomingListas.contains(existing.getNroLista()));

        ProductEntity saved = productRepository.saveAndFlush(entity);
        return toProductDomain(saved);
    }

    @Override
    public PriceHistoryEntry save(PriceHistoryEntry entry) {
        PriceHistoryEntity entity = new PriceHistoryEntity();
        entity.setProductoId(entry.productoId());
        entity.setUserId(entry.userId());
        entity.setPrecioCostoAnterior(entry.precioCostoAnterior());
        entity.setPrecioCostoNuevo(entry.precioCostoNuevo());
        entity.setPrecioLista1Anterior(entry.precioLista1Anterior());
        entity.setPrecioLista1Nuevo(entry.precioLista1Nuevo());
        entity.setMotivo(entry.motivo());
        entity.setFechaCambio(entry.fechaCambio());
        return toPriceHistoryDomain(priceHistoryRepository.save(entity));
    }

    @Override
    public List<PriceHistoryEntry> findByProductIdOrderByFechaDesc(Long productId) {
        return priceHistoryRepository.findAllByProductoIdOrderByFechaCambioDesc(productId)
                .stream()
                .map(this::toPriceHistoryDomain)
                .toList();
    }

    private Element toElementDomain(ElementEntity e) {
        return new Element(
                e.getId(),
                e.getCodigoBarras(),
                e.getNombre(),
                e.getDescripcion(),
                e.getMarcaId(),
                e.getCategoriaId(),
                e.getUnidadMedidaId(),
                e.getImagenUrl(),
                e.getCreatedAt()
        );
    }

    private Product toProductDomain(ProductEntity p) {
        List<ProductPrice> prices = p.getListasPrecios().stream()
                .map(lp -> new ProductPrice(
                        lp.getId(),
                        p.getId(),
                        lp.getNroLista(),
                        lp.getMargenUtilidad(),
                        lp.getPrecioFinal()
                ))
                .toList();

        return new Product(
                p.getId(),
                toElementDomain(p.getElemento()),
                p.getCompanyId(),
                p.getProveedorId(),
                p.getIvaConfigId(),
                p.getPrecioCosto(),
                p.getStockActual(),
                p.getStockMinimo(),
                p.getStockIdeal(),
                p.getUbicacion(),
                p.isVisible(),
                p.getVersion(),
                p.getPrecioActualizadoAt(),
                p.getUltimaVentaAt(),
                p.getUpdatedAt(),
                prices
        );
    }

    private PriceHistoryEntry toPriceHistoryDomain(PriceHistoryEntity e) {
        return new PriceHistoryEntry(
                e.getId(),
                e.getProductoId(),
                e.getUserId(),
                e.getPrecioCostoAnterior(),
                e.getPrecioCostoNuevo(),
                e.getPrecioLista1Anterior(),
                e.getPrecioLista1Nuevo(),
                e.getMotivo(),
                e.getFechaCambio()
        );
    }
}
