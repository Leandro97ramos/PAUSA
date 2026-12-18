package com.pausa.api.sales.domain.port.out;

import com.pausa.api.sales.domain.model.SaleReturn;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public interface SaleReturnRepositoryPort {

    SaleReturn save(SaleReturn saleReturn);

    List<SaleReturn> findByVentaIdOrderByFechaDesc(Long ventaId);

    Map<Long, BigDecimal> sumReturnedQuantitiesByVentaId(Long ventaId);
}
