package com.pausa.api.sales.domain.port.in;

import com.pausa.api.sales.domain.model.QuickSalePending;

import java.math.BigDecimal;
import java.util.List;

public interface ReconcileQuickSaleUseCase {

    enum ReconcileAction {
        VENTA_SUELTA,
        VINCULAR_PRODUCTOS
    }

    record ImputationInput(
            Long productoId,
            BigDecimal cantidad,
            BigDecimal montoImputado
    ) {
    }

    record ReconcileCommand(
            ReconcileAction accion,
            List<ImputationInput> imputaciones
    ) {
    }

    record ReconcileResult(
            QuickSalePending quickSale,
            List<String> alertasStock
    ) {
    }

    List<QuickSalePending> listQuickSales(String estado);

    ReconcileResult reconcile(Long quickSaleId, ReconcileCommand command);
}
