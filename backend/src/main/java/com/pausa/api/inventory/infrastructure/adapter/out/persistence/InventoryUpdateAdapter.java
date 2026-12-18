package com.pausa.api.inventory.infrastructure.adapter.out.persistence;

import com.pausa.api.inventory.domain.port.out.PosInventoryPort;
import com.pausa.api.shared.domain.exception.ResourceNotFoundException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

/**
 * Adaptador de actualización atómica de stock para el POS (RN-POS-01 y RN-POS-06).
 * Nunca bloquea ventas presenciales si stock_actual queda en <= 0; devuelve alerta informativa.
 */
@Component
public class InventoryUpdateAdapter implements PosInventoryPort {

    private final ProductJpaRepository productRepository;

    public InventoryUpdateAdapter(ProductJpaRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public ProductPosSnapshot requireProductSnapshot(Long productId, Long companyId) {
        ProductEntity entity = productRepository.findByIdAndCompanyId(productId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "INV_PRODUCT_NOT_FOUND",
                        "Producto ID " + productId + " no encontrado en esta sucursal"
                ));

        return new ProductPosSnapshot(
                entity.getId(),
                entity.getElemento().getCodigoBarras(),
                entity.getElemento().getNombre(),
                entity.getPrecioCosto(),
                entity.getStockActual(),
                entity.getStockMinimo(),
                entity.isVisible()
        );
    }

    @Override
    @Transactional
    public StockDeductionResult deductStockAtomically(Long productId, Long companyId, BigDecimal cantidad) {
        Instant now = Instant.now();
        int updated = productRepository.deductStockAtomically(productId, companyId, cantidad, now);
        if (updated == 0) {
            throw new ResourceNotFoundException(
                    "INV_PRODUCT_NOT_FOUND",
                    "No se pudo descontar stock: producto ID " + productId + " no encontrado"
            );
        }

        ProductEntity after = productRepository.findByIdAndCompanyId(productId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "INV_PRODUCT_NOT_FOUND",
                        "Producto ID " + productId + " no encontrado tras descuento de stock"
                ));

        BigDecimal resultingStock = after.getStockActual();
        BigDecimal minStock = after.getStockMinimo();
        String nombre = after.getElemento().getNombre();

        if (resultingStock.compareTo(BigDecimal.ZERO) <= 0) {
            return new StockDeductionResult(
                    productId,
                    nombre,
                    resultingStock,
                    minStock,
                    true,
                    "Alerta de auditoría: '" + nombre + "' quedó con stock en cero o negativo ("
                            + resultingStock.setScale(2, RoundingMode.HALF_UP) + ")"
            );
        }

        if (resultingStock.compareTo(minStock) <= 0) {
            return new StockDeductionResult(
                    productId,
                    nombre,
                    resultingStock,
                    minStock,
                    true,
                    "Stock crítico: '" + nombre + "' alcanzó nivel mínimo ("
                            + resultingStock.setScale(2, RoundingMode.HALF_UP) + " / mín "
                            + minStock.setScale(2, RoundingMode.HALF_UP) + ")"
            );
        }

        return new StockDeductionResult(productId, nombre, resultingStock, minStock, false, null);
    }

    @Override
    @Transactional
    public void restoreStockAtomically(Long productId, Long companyId, BigDecimal cantidad) {
        int updated = productRepository.restoreStockAtomically(productId, companyId, cantidad, Instant.now());
        if (updated == 0) {
            throw new ResourceNotFoundException(
                    "INV_PRODUCT_NOT_FOUND",
                    "No se pudo reintegrar stock: producto ID " + productId + " no encontrado"
            );
        }
    }
}
