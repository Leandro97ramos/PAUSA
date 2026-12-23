package com.pausa.api.inventory.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Instancia comercial de un elemento en una sucursal (tabla productos).
 */
public record Product(
        Long id,
        Element element,
        Long companyId,
        Long proveedorId,
        Long ivaConfigId,
        BigDecimal precioCosto,
        BigDecimal stockActual,
        BigDecimal stockMinimo,
        BigDecimal stockIdeal,
        String ubicacion,
        boolean visible,
        Long version,
        Instant precioActualizadoAt,
        Instant ultimaVentaAt,
        Instant updatedAt,
        List<ProductPrice> listasPrecios
) {
    /**
     * RN-INV-05: Semáforo de stock crítico cuando stock_actual <= 0 o stock_actual <= stock_minimo.
     */
    public boolean isStockCritico() {
        if (stockActual == null) {
            return false;
        }
        if (stockActual.compareTo(BigDecimal.ZERO) <= 0) {
            return true;
        }
        return stockMinimo != null && stockActual.compareTo(stockMinimo) <= 0;
    }

    public long diasDesdeUltimoCambioPrecio(Instant referenceTime) {
        if (precioActualizadoAt == null || referenceTime == null) {
            return 0L;
        }
        long days = ChronoUnit.DAYS.between(precioActualizadoAt, referenceTime);
        return Math.max(days, 0L);
    }

    public BigDecimal getPrecioLista1() {
        if (listasPrecios == null) {
            return BigDecimal.ZERO;
        }
        return listasPrecios.stream()
                .filter(p -> p.nroLista() == 1)
                .map(ProductPrice::precioFinal)
                .findFirst()
                .orElse(BigDecimal.ZERO);
    }
}
