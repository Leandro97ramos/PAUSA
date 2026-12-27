package com.pausa.api.auth.domain.port.in;

import java.util.List;

public interface ManageEmployeesUseCase {

    record EmployeeSummary(
            Long id,
            String nombre,
            String rolOperativo,
            boolean visible,
            boolean tienePinRapido
    ) {
    }

    record CreateEmployeeCommand(
            String nombre,
            String rolOperativo,
            String pinRapido
    ) {
    }

    record UpdateEmployeeCommand(
            String nombre,
            String rolOperativo,
            String pinRapido,
            boolean limpiarPin,
            Boolean visible
    ) {
    }

    List<EmployeeSummary> listEmployees(boolean includeHidden);

    EmployeeSummary createEmployee(CreateEmployeeCommand command);

    EmployeeSummary updateEmployee(Long id, UpdateEmployeeCommand command);

    EmployeeSummary deactivateEmployee(Long id);
}
