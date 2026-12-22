package com.pausa.api.sales.infrastructure.adapter.out.persistence;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

public interface SaleJpaRepository extends JpaRepository<SaleEntity, Long> {

    Optional<SaleEntity> findByIdAndCompanyId(Long id, Long companyId);

    @Query("""
            SELECT s FROM SaleEntity s
            WHERE s.companyId = :companyId
              AND (:filterTurno = FALSE OR s.turnoId = :turnoId)
              AND (:filterEstado = FALSE OR UPPER(s.estado) = :estado)
              AND (:filterDesde = FALSE OR s.fecha >= :desde)
              AND (:filterHasta = FALSE OR s.fecha <= :hasta)
            ORDER BY s.fecha DESC
            """)
    Page<SaleEntity> search(
            @Param("companyId") Long companyId,
            @Param("filterTurno") boolean filterTurno,
            @Param("turnoId") Long turnoId,
            @Param("filterEstado") boolean filterEstado,
            @Param("estado") String estado,
            @Param("filterDesde") boolean filterDesde,
            @Param("desde") Instant desde,
            @Param("filterHasta") boolean filterHasta,
            @Param("hasta") Instant hasta,
            Pageable pageable
    );

    @Query(value = """
            SELECT COALESCE(SUM(pv.monto), 0)
            FROM pagos_venta pv
            JOIN ventas v ON v.id = pv.venta_id
            JOIN configuracion_detalle cd ON cd.id = pv.metodo_pago_config_id
            WHERE v.turno_id = :turnoId
              AND UPPER(cd.code) = UPPER(:methodCode)
            """, nativeQuery = true)
    BigDecimal sumPaymentsByTurnoAndMethodCode(
            @Param("turnoId") Long turnoId,
            @Param("methodCode") String methodCode
    );

    @Query(value = """
            SELECT
              COALESCE((
                SELECT SUM(
                  (dv.subtotal - COALESCE(ret.monto_dev, 0))
                  - (CASE WHEN dv.es_rapido = FALSE
                          THEN (dv.cantidad - COALESCE(ret.cant_dev, 0)) * dv.costo_unitario_historico
                          ELSE 0 END)
                )
                FROM detalle_ventas dv
                JOIN ventas v ON v.id = dv.venta_id
                LEFT JOIN (
                  SELECT detalle_venta_id,
                         SUM(cantidad) AS cant_dev,
                         SUM(monto_reintegro) AS monto_dev
                  FROM devoluciones_venta_detalle
                  GROUP BY detalle_venta_id
                ) ret ON ret.detalle_venta_id = dv.id
                WHERE v.turno_id = :turnoId
              ), 0)
              -
              COALESCE((
                SELECT SUM(vri.cantidad * vri.costo_unitario_historico)
                FROM ventas_rapidas_imputaciones vri
                JOIN ventas_rapidas_pendientes vrp ON vrp.id = vri.venta_rapida_id
                JOIN detalle_ventas dv2 ON dv2.id = vrp.detalle_venta_id
                JOIN ventas v2 ON v2.id = dv2.venta_id
                WHERE v2.turno_id = :turnoId
              ), 0)
            """, nativeQuery = true)
    BigDecimal calculateShiftGrossProfit(@Param("turnoId") Long turnoId);
}
