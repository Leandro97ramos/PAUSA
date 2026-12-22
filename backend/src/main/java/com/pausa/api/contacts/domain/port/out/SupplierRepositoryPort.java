package com.pausa.api.contacts.domain.port.out;

import com.pausa.api.contacts.domain.model.Supplier;

import java.util.List;
import java.util.Optional;

public interface SupplierRepositoryPort {

    List<Supplier> findSuppliersByCompany(Long companyId, String query, boolean includeHidden);

    Optional<Supplier> findSupplierByIdAndCompanyId(Long id, Long companyId);

    Supplier saveSupplier(Supplier supplier);
}
