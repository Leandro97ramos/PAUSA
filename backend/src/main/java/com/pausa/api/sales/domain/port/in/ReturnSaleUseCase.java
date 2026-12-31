package com.pausa.api.sales.domain.port.in;

import com.pausa.api.sales.domain.model.Sale;
import com.pausa.api.sales.domain.model.SaleReturn;

import java.math.BigDecimal;
import java.util.List;

public interface ReturnSaleUseCase {

    record ReturnItemInput(
            Long detalleVentaId,
            BigDecimal cantidad,
            BigDecimal montoReintegro
    ) {
    }

    record RegisterReturnCommand(
            Long motivoDevolucionConfigId,
            Long metodoReintegroConfigId,
            boolean reintegrarStock,
            String observaciones,
            List<ReturnItemInput> itemsDevueltos,
            Long clienteId
    ) {
        public RegisterReturnCommand(
                Long motivoDevolucionConfigId,
                Long metodoReintegroConfigId,
                boolean reintegrarStock,
                String observaciones,
                List<ReturnItemInput> itemsDevueltos
        ) {
            this(
                    motivoDevolucionConfigId,
                    metodoReintegroConfigId,
                    reintegrarStock,
                    observaciones,
                    itemsDevueltos,
                    null
            );
        }
    }

    record ReturnSaleResult(
            Sale updatedSale,
            SaleReturn devolucion
    ) {
    }

    ReturnSaleResult registerReturn(Long saleId, RegisterReturnCommand command);
}
