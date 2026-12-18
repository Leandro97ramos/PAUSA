package com.pausa.api.inventory.domain.port.out;

import java.math.BigDecimal;

/**
 * Puerto de inventario consumido por el POS (01.1) para snapshot de costos (RN-POS-02),
 * descuento atómico sin bloqueo en mostrador (RN-POS-01) y reintegro por devolución (RN-POS-06).
 */
public interface PosInventoryPort {

    record ProductPosSnapshot(
            Long productId,
            String codigoBarras,
            String nombre,
            BigDecimal precioCosto,
            BigDecimal stockActual,
            BigDecimal stockMinimo,
            boolean visible
    ) {
    }

    record StockDeductionResult(
            Long productId,
            String nombre,
            BigDecimal stockResultante,
            BigDecimal stockMinimo,
            boolean alertaAuditoria,
            String mensajeAlerta
    ) {
    }

    ProductPosSnapshot requireProductSnapshot(Long productId, Long companyId);

    StockDeductionResult deductStockAtomically(Long productId, Long companyId, BigDecimal cantidad);

    void restoreStockAtomically(Long productId, Long companyId, BigDecimal cantidad);
}
