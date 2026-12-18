package com.pausa.api.inventory.domain.port.in;

import com.pausa.api.inventory.domain.model.RoundingRule;

import java.math.BigDecimal;
import java.util.List;

public interface BulkPriceUpdateUseCase {

    record BulkPriceUpdateCommand(
            BigDecimal porcentaje,
            Long categoriaConfigId,
            Long marcaConfigId,
            List<Long> productIds,
            RoundingRule redondeo,
            String motivo
    ) {
    }

    record BulkPriceUpdateResult(
            int productosActualizados
    ) {
    }

    BulkPriceUpdateResult applyBulkPercentage(BulkPriceUpdateCommand command);
}
