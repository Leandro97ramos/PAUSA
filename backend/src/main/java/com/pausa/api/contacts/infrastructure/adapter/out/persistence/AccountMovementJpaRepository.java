package com.pausa.api.contacts.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface AccountMovementJpaRepository extends JpaRepository<AccountMovementEntity, Long> {

    List<AccountMovementEntity> findAllByClienteIdOrderByFechaDescIdDesc(Long clienteId);

    @Query(value = """
            SELECT COALESCE(SUM(ccm.monto), 0)
            FROM cuenta_corriente_movimientos ccm
            JOIN configuracion_detalle cd ON cd.id = ccm.metodo_pago_config_id
            WHERE ccm.caja_sesion_id = :cajaSesionId
              AND ccm.tipo_movimiento = 'ABONO'
              AND UPPER(cd.code) = UPPER(:methodCode)
            """, nativeQuery = true)
    BigDecimal sumAbonosByCajaSesionAndMethodCode(
            @Param("cajaSesionId") Long cajaSesionId,
            @Param("methodCode") String methodCode
    );
}
