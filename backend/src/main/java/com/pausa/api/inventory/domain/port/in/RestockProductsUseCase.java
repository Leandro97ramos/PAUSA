package com.pausa.api.inventory.domain.port.in;

import java.math.BigDecimal;
import java.util.List;

/**
 * Caso de uso para el Ingreso Rápido de Mercadería / Reposición de Stock (Módulo 01.4).
 */
public interface RestockProductsUseCase {

    record RestockItemInput(
            Long productoId,
            BigDecimal cantidadRecibida,
            BigDecimal nuevoPrecioCosto,
            boolean actualizarPrecios
    ) {
    }

    record RestockCommand(
            Long proveedorId,
            String motivo,
            List<RestockItemInput> items
    ) {
    }

    record RestockResult(
            int productosActualizados,
            BigDecimal totalUnidadesIngresadas,
            BigDecimal montoTotalEstimado
    ) {
    }

    RestockResult restock(RestockCommand command);
}
