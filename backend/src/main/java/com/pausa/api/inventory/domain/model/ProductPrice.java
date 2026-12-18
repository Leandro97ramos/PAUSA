package com.pausa.api.inventory.domain.model;

import java.math.BigDecimal;

/**
 * Lista de precio (1 a 5) asociada a un producto (tabla productos_precios).
 */
public record ProductPrice(
        Long id,
        Long productoId,
        int nroLista,
        BigDecimal margenUtilidad,
        BigDecimal precioFinal
) {
}
