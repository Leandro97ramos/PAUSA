package com.pausa.api.inventory.domain.port.in;

import com.pausa.api.inventory.domain.model.Product;
import com.pausa.api.inventory.domain.model.RoundingRule;

import java.math.BigDecimal;
import java.util.List;

public interface ManageProductUseCase {

    record IdentityInput(
            String codigoBarras,
            String nombre,
            String descripcion,
            Long marcaConfigId,
            Long categoriaConfigId,
            Long unidadConfigId,
            String imagenUrl
    ) {
    }

    record PriceListInput(
            int nroLista,
            BigDecimal margenUtilidad,
            BigDecimal precioFinal
    ) {
    }

    record FinanceInput(
            BigDecimal precioCosto,
            Long ivaConfigId,
            RoundingRule redondeo,
            List<PriceListInput> listasPrecios
    ) {
    }

    record LogisticsInput(
            BigDecimal stockActual,
            BigDecimal stockMinimo,
            BigDecimal stockIdeal,
            String ubicacion,
            Long proveedorId
    ) {
    }

    record CreateProductCommand(
            IdentityInput identidad,
            FinanceInput finanzas,
            LogisticsInput logistica
    ) {
    }

    record UpdateProductCommand(
            Long version,
            IdentityInput identidad,
            FinanceInput finanzas,
            LogisticsInput logistica,
            String motivoCambioPrecio
    ) {
    }

    Product create(CreateProductCommand command);

    Product update(Long productId, UpdateProductCommand command);

    Product deactivate(Long productId);

    Product reactivate(Long productId);
}
