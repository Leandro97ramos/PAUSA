package com.pausa.api.auth.domain.port.out;

import com.pausa.api.auth.domain.model.Employee;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public interface EmployeeRepositoryPort {

    Optional<Employee> findByIdAndCompanyId(Long id, Long companyId);

    List<Employee> findVisibleByCompanyId(Long companyId);

    List<Employee> findAllByCompanyId(Long companyId);

    boolean existsVisibleByCompanyIdAndNombreIgnoreCase(Long companyId, String nombre);

    boolean existsVisibleByCompanyIdAndNombreIgnoreCaseAndIdNot(Long companyId, String nombre, Long id);

    long countVisibleByCompanyId(Long companyId);

    Map<Long, String> findNamesByIds(Set<Long> employeeIds);

    Employee save(Employee employee);
}
