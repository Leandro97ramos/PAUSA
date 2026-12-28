package com.pausa.api.contacts.domain.port.out;

/**
 * Puerto para validar pertenencia y vigencia de proveedores por sucursal (aislamiento multi-tenant).
 */
public interface SupplierValidationPort {

    void validateSupplierBelongsToCompany(Long supplierId, Long companyId);
}
