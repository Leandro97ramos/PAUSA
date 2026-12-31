package com.pausa.api.auth.infrastructure.adapter.out.persistence;

import com.pausa.api.auth.domain.model.Employee;
import com.pausa.api.auth.domain.port.out.EmployeeRepositoryPort;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class EmployeePersistenceAdapter implements EmployeeRepositoryPort {

    private final EmployeeJpaRepository jpaRepository;

    public EmployeePersistenceAdapter(EmployeeJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public Optional<Employee> findByIdAndCompanyId(Long id, Long companyId) {
        return jpaRepository.findByIdAndCompanyId(id, companyId).map(this::toDomain);
    }

    @Override
    public List<Employee> findVisibleByCompanyId(Long companyId) {
        return jpaRepository.findAllByCompanyIdAndVisibleTrueOrderByNombreAsc(companyId).stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public List<Employee> findAllByCompanyId(Long companyId) {
        return jpaRepository.findAllByCompanyIdOrderByNombreAsc(companyId).stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public boolean existsVisibleByCompanyIdAndNombreIgnoreCase(Long companyId, String nombre) {
        return jpaRepository.existsVisibleByCompanyIdAndNombreIgnoreCase(companyId, nombre);
    }

    @Override
    public boolean existsVisibleByCompanyIdAndNombreIgnoreCaseAndIdNot(Long companyId, String nombre, Long id) {
        return jpaRepository.existsVisibleByCompanyIdAndNombreIgnoreCaseAndIdNot(companyId, nombre, id);
    }

    @Override
    public long countVisibleByCompanyId(Long companyId) {
        return jpaRepository.countByCompanyIdAndVisibleTrue(companyId);
    }

    @Override
    public Map<Long, String> findNamesByIds(Set<Long> employeeIds) {
        if (employeeIds == null || employeeIds.isEmpty()) {
            return Map.of();
        }
        return jpaRepository.findAllById(employeeIds).stream()
                .collect(Collectors.toMap(EmployeeEntity::getId, EmployeeEntity::getNombre));
    }

    @Override
    public Employee save(Employee employee) {
        EmployeeEntity entity = employee.id() != null
                ? jpaRepository.findById(employee.id()).orElseGet(EmployeeEntity::new)
                : new EmployeeEntity();

        entity.setCompanyId(employee.companyId());
        entity.setNombre(employee.nombre());
        entity.setRolOperativo(employee.rolOperativo());
        entity.setPinRapidoHash(employee.pinRapidoHash());
        entity.setVisible(employee.visible());
        entity.setUpdatedAt(Instant.now());

        return toDomain(jpaRepository.save(entity));
    }

    private Employee toDomain(EmployeeEntity e) {
        return new Employee(
                e.getId(),
                e.getCompanyId(),
                e.getNombre(),
                e.getRolOperativo(),
                e.getPinRapidoHash(),
                e.isVisible()
        );
    }
}
