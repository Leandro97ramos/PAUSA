package com.pausa.api.treasury.domain.port.out;

/**
 * Puerto para resolver el caja_sesion_id abierto asociado a un turno activo (RN-TUR-03 / RN-FIA-02).
 */
public interface ActiveCashSessionPort {

    Long requireOpenCashSessionIdByTurno(Long turnoId);
}
