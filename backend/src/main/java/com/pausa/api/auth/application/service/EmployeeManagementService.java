package com.pausa.api.auth.application.service;

import com.pausa.api.auth.domain.model.Employee;
import com.pausa.api.auth.domain.port.in.ManageEmployeesUseCase;
import com.pausa.api.auth.domain.port.out.EmployeeRepositoryPort;
import com.pausa.api.shared.domain.exception.ConflictException;
import com.pausa.api.shared.domain.exception.DomainException;
import com.pausa.api.shared.domain.exception.ForbiddenOperationException;
import com.pausa.api.shared.domain.exception.ResourceNotFoundException;
import com.pausa.api.shared.domain.port.out.CurrentUserPort;
import com.pausa.api.subscriptions.domain.port.out.SubscriptionLimitPort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class EmployeeManagementService implements ManageEmployeesUseCase {

    private static final Set<String> VALID_ROLES = Set.of("CAJERO", "ENCARGADO", "ADMIN");

    private final EmployeeRepositoryPort employeeRepository;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUserPort currentUserPort;
    private final SubscriptionLimitPort subscriptionLimitPort;

    public EmployeeManagementService(
            EmployeeRepositoryPort employeeRepository,
            PasswordEncoder passwordEncoder,
            CurrentUserPort currentUserPort,
            SubscriptionLimitPort subscriptionLimitPort
    ) {
        this.employeeRepository = employeeRepository;
        this.passwordEncoder = passwordEncoder;
        this.currentUserPort = currentUserPort;
        this.subscriptionLimitPort = subscriptionLimitPort;
    }

    @Override
    public List<EmployeeSummary> listEmployees(boolean includeHidden) {
        if (includeHidden) {
            requireAdmin();
        }
        Long companyId = currentUserPort.getCurrentCompanyId();
        List<Employee> employees = includeHidden
                ? employeeRepository.findAllByCompanyId(companyId)
                : employeeRepository.findVisibleByCompanyId(companyId);
        return employees.stream().map(this::toSummary).toList();
    }

    @Override
    @Transactional
    public EmployeeSummary createEmployee(CreateEmployeeCommand command) {
        requireAdmin();
        Long companyId = currentUserPort.getCurrentCompanyId();

        String nombre = command.nombre() != null ? command.nombre().trim() : "";
        String rol = command.rolOperativo() != null ? command.rolOperativo().trim().toUpperCase() : "CAJERO";

        if (nombre.isBlank()) {
            throw new DomainException("EMP_NAME_REQUIRED", "El nombre del empleado es obligatorio") {};
        }
        if (!VALID_ROLES.contains(rol)) {
            throw new DomainException("EMP_INVALID_ROLE", "El rol operativo debe ser CAJERO, ENCARGADO o ADMIN") {};
        }
        if (employeeRepository.existsVisibleByCompanyIdAndNombreIgnoreCase(companyId, nombre)) {
            throw new ConflictException("EMP_NAME_EXISTS", "Ya existe un empleado activo con el nombre '" + nombre + "'");
        }
        subscriptionLimitPort.validateMaxEmployeesLimit(companyId, employeeRepository.countVisibleByCompanyId(companyId));

        String pinHash = null;
        if (command.pinRapido() != null && !command.pinRapido().isBlank()) {
            validatePinFormat(command.pinRapido().trim());
            pinHash = passwordEncoder.encode(command.pinRapido().trim());
        }

        Employee saved = employeeRepository.save(new Employee(
                null,
                companyId,
                nombre,
                rol,
                pinHash,
                true
        ));
        return toSummary(saved);
    }

    @Override
    @Transactional
    public EmployeeSummary updateEmployee(Long id, UpdateEmployeeCommand command) {
        requireAdmin();
        Long companyId = currentUserPort.getCurrentCompanyId();

        Employee existing = employeeRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("EMP_NOT_FOUND", "Empleado no encontrado en esta sucursal"));

        String nombre = (command.nombre() != null && !command.nombre().isBlank())
                ? command.nombre().trim()
                : existing.nombre();
        String rol = (command.rolOperativo() != null && !command.rolOperativo().isBlank())
                ? command.rolOperativo().trim().toUpperCase()
                : existing.rolOperativo();
        if (!VALID_ROLES.contains(rol)) {
            throw new DomainException("EMP_INVALID_ROLE", "El rol operativo debe ser CAJERO, ENCARGADO o ADMIN") {};
        }

        boolean visible = command.visible() != null ? command.visible() : existing.visible();
        if (visible && employeeRepository.existsVisibleByCompanyIdAndNombreIgnoreCaseAndIdNot(companyId, nombre, existing.id())) {
            throw new ConflictException("EMP_NAME_EXISTS", "Ya existe otro empleado activo con el nombre '" + nombre + "'");
        }
        if (!existing.visible() && visible) {
            subscriptionLimitPort.validateMaxEmployeesLimit(companyId, employeeRepository.countVisibleByCompanyId(companyId));
        }

        String pinHash = existing.pinRapidoHash();
        if (command.limpiarPin()) {
            pinHash = null;
        } else if (command.pinRapido() != null && !command.pinRapido().isBlank()) {
            validatePinFormat(command.pinRapido().trim());
            pinHash = passwordEncoder.encode(command.pinRapido().trim());
        }

        Employee saved = employeeRepository.save(new Employee(
                existing.id(),
                existing.companyId(),
                nombre,
                rol,
                pinHash,
                visible
        ));
        return toSummary(saved);
    }

    @Override
    @Transactional
    public EmployeeSummary deactivateEmployee(Long id) {
        requireAdmin();
        Long companyId = currentUserPort.getCurrentCompanyId();

        Employee existing = employeeRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("EMP_NOT_FOUND", "Empleado no encontrado en esta sucursal"));

        Employee saved = employeeRepository.save(new Employee(
                existing.id(),
                existing.companyId(),
                existing.nombre(),
                existing.rolOperativo(),
                existing.pinRapidoHash(),
                false
        ));
        return toSummary(saved);
    }

    private void requireAdmin() {
        if (!"ADMIN".equalsIgnoreCase(currentUserPort.getCurrentRole())) {
            throw new ForbiddenOperationException("EMP_ADMIN_REQUIRED", "Solo un administrador puede gestionar empleados");
        }
    }

    private static void validatePinFormat(String pin) {
        if (!pin.matches("\\d{4,6}")) {
            throw new DomainException("EMP_INVALID_PIN", "El PIN rápido debe contener entre 4 y 6 dígitos numéricos") {};
        }
    }

    private EmployeeSummary toSummary(Employee e) {
        return new EmployeeSummary(
                e.id(),
                e.nombre(),
                e.rolOperativo(),
                e.visible(),
                e.hasQuickPin()
        );
    }
}
