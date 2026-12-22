package com.pausa.api.contacts.domain.port.in;

import com.pausa.api.contacts.domain.model.Supplier;

import java.util.List;

public interface ManageSuppliersUseCase {

    record CreateSupplierCommand(
            String nombre,
            String telefono,
            String cuit,
            String email,
            String notas
    ) {
    }

    record UpdateSupplierCommand(
            String nombre,
            String telefono,
            String cuit,
            String email,
            String notas,
            Boolean visible
    ) {
    }

    List<Supplier> listSuppliers(String query, boolean includeHidden);

    Supplier getSupplierById(Long id);

    Supplier createSupplier(CreateSupplierCommand command);

    Supplier updateSupplier(Long id, UpdateSupplierCommand command);

    Supplier deactivateSupplier(Long id);
}
