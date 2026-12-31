package com.pausa.api.auth.application.service;

import com.pausa.api.auth.domain.model.Employee;
import com.pausa.api.auth.domain.port.in.ManageEmployeesUseCase;
import com.pausa.api.auth.domain.port.out.EmployeeRepositoryPort;
import com.pausa.api.shared.domain.exception.ConflictException;
import com.pausa.api.shared.domain.exception.ForbiddenOperationException;
import com.pausa.api.shared.domain.port.out.CurrentUserPort;
import com.pausa.api.subscriptions.domain.exception.PlanLimitReachedException;
import com.pausa.api.subscriptions.domain.port.out.SubscriptionLimitPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmployeeManagementServiceTest {

    @Mock private EmployeeRepositoryPort employeeRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private CurrentUserPort currentUserPort;
    @Mock private SubscriptionLimitPort subscriptionLimitPort;

    private EmployeeManagementService service;

    @BeforeEach
    void setUp() {
        service = new EmployeeManagementService(
                employeeRepository,
                passwordEncoder,
                currentUserPort,
                subscriptionLimitPort
        );
        lenient().when(currentUserPort.getCurrentCompanyId()).thenReturn(7L);
        lenient().when(currentUserPort.getCurrentRole()).thenReturn("ADMIN");
    }

    @Test
    void createEmployee_usesJwtCompanyIdAndHashesPinWithoutTouchingUsuarios() {
        when(employeeRepository.existsVisibleByCompanyIdAndNombreIgnoreCase(7L, "Lucas Pérez")).thenReturn(false);
        when(passwordEncoder.encode("4321")).thenReturn("bcrypt:4321");
        when(employeeRepository.save(any())).thenAnswer(inv -> {
            Employee e = inv.getArgument(0);
            return new Employee(55L, e.companyId(), e.nombre(), e.rolOperativo(), e.pinRapidoHash(), e.visible());
        });

        var created = service.createEmployee(new ManageEmployeesUseCase.CreateEmployeeCommand(
                "Lucas Pérez", "ENCARGADO", "4321"
        ));

        ArgumentCaptor<Employee> captor = ArgumentCaptor.forClass(Employee.class);
        verify(employeeRepository).save(captor.capture());
        assertEquals(7L, captor.getValue().companyId());
        assertEquals("ENCARGADO", captor.getValue().rolOperativo());
        assertEquals("bcrypt:4321", captor.getValue().pinRapidoHash());
        assertTrue(created.tienePinRapido());
        assertTrue(created.visible());
    }

    @Test
    void createEmployee_rejectsDuplicateActiveNameInSameCompany() {
        when(employeeRepository.existsVisibleByCompanyIdAndNombreIgnoreCase(7L, "Ana")).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.createEmployee(
                new ManageEmployeesUseCase.CreateEmployeeCommand("Ana", "CAJERO", null)
        ));
    }

    @Test
    void deactivateEmployee_performsLogicalDelete() {
        Employee existing = new Employee(55L, 7L, "Ana", "CAJERO", "pin", true);
        when(employeeRepository.findByIdAndCompanyId(55L, 7L)).thenReturn(Optional.of(existing));
        when(employeeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var result = service.deactivateEmployee(55L);

        assertFalse(result.visible());
        verify(employeeRepository).save(argThat(e -> e.id().equals(55L) && !e.visible() && e.companyId().equals(7L)));
    }

    @Test
    void listEmployees_allowsActiveListForCajeroButRejectsIncludeHiddenForNonAdmin() {
        when(currentUserPort.getCurrentRole()).thenReturn("CAJERO");
        when(employeeRepository.findVisibleByCompanyId(7L)).thenReturn(List.of(
                new Employee(1L, 7L, "Ana", "CAJERO", null, true)
        ));

        var visibleList = service.listEmployees(false);
        assertEquals(1, visibleList.size());
        assertThrows(ForbiddenOperationException.class, () -> service.listEmployees(true));
    }

    @Test
    void createEmployee_throwsPlanLimitReachedAndDoesNotSaveWhenAtLimit() {
        when(employeeRepository.existsVisibleByCompanyIdAndNombreIgnoreCase(7L, "Nuevo")).thenReturn(false);
        when(employeeRepository.countVisibleByCompanyId(7L)).thenReturn(3L);
        doThrow(new PlanLimitReachedException("max_empleados", 3L, 3, "Tope alcanzado"))
                .when(subscriptionLimitPort).validateMaxEmployeesLimit(7L, 3L);

        assertThrows(PlanLimitReachedException.class, () -> service.createEmployee(
                new ManageEmployeesUseCase.CreateEmployeeCommand("Nuevo", "CAJERO", null)
        ));
        verify(employeeRepository, never()).save(any());
    }
}
