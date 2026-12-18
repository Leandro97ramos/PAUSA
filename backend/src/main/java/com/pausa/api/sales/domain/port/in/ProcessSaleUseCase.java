package com.pausa.api.sales.domain.port.in;

import com.pausa.api.sales.domain.model.Sale;

import java.math.BigDecimal;
import java.util.List;

public interface ProcessSaleUseCase {

    record SaleItemInput(
            Long productoId,
            String descripcionManual,
            boolean esRapido,
            Integer nroLista,
            BigDecimal cantidad,
            BigDecimal precioUnitario,
            BigDecimal descuento
    ) {
    }

    record SalePaymentInput(
            Long metodoPagoConfigId,
            BigDecimal monto
    ) {
    }

    record ProcessSaleCommand(
            Long clienteId,
            String nroComprobante,
            int nroListaDefault,
            List<SaleItemInput> items,
            List<SalePaymentInput> pagos
    ) {
    }

    record SaleConfirmationResult(
            Sale sale,
            BigDecimal vuelto,
            List<String> alertasStock
    ) {
    }

    SaleConfirmationResult processSale(ProcessSaleCommand command);
}
