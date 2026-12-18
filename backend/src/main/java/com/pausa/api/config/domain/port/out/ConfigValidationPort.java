package com.pausa.api.config.domain.port.out;

/**
 * Puerto reutilizable entre módulos para validar FKs hacia configuracion_detalle (RN-CFG-03).
 */
public interface ConfigValidationPort {

    void validateDetailBelongsToHeader(Long detailId, String expectedHeaderCode, Long companyId);
}
