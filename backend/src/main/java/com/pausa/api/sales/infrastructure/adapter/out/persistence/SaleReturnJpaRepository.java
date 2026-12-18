package com.pausa.api.sales.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface SaleReturnJpaRepository extends JpaRepository<SaleReturnEntity, Long> {

    List<SaleReturnEntity> findAllByVentaIdOrderByFechaDesc(Long ventaId);

    @Query(value = """
            SELECT COALESCE(SUM(dv.monto_devuelto), 0)
            FROM devoluciones_venta dv
            JOIN configuracion_detalle cd ON cd.id = dv.metodo_reintegro_config_id
            WHERE dv.turno_id = :turnoId
              AND UPPER(cd.code) = 'EFECTIVO'
            """, nativeQuery = true)
    BigDecimal sumCashRefundsByTurno(@Param("turnoId") Long turnoId);
}
