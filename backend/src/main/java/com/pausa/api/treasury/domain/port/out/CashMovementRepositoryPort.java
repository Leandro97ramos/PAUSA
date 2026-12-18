package com.pausa.api.treasury.domain.port.out;

import com.pausa.api.treasury.domain.model.CashMovement;

import java.math.BigDecimal;
import java.util.List;

public interface CashMovementRepositoryPort {

    CashMovement save(CashMovement movement);

    List<CashMovement> findByCajaSesionIdOrderByFechaDesc(Long cajaSesionId);

    BigDecimal sumByCajaSesionIdAndEsIngreso(Long cajaSesionId, boolean esIngreso);
}
