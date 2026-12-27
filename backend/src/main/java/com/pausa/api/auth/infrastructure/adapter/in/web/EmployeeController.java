package com.pausa.api.auth.infrastructure.adapter.in.web;

import com.pausa.api.auth.domain.port.in.ManageEmployeesUseCase;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/empleados")
public class EmployeeController {

    private final ManageEmployeesUseCase manageEmployeesUseCase;

    public EmployeeController(ManageEmployeesUseCase manageEmployeesUseCase) {
        this.manageEmployeesUseCase = manageEmployeesUseCase;
    }

    public record EmployeeResponse(
            Long id,
            String nombre,
            String rol_operativo,
            boolean visible,
            boolean tiene_pin_rapido
    ) {
        static EmployeeResponse from(ManageEmployeesUseCase.EmployeeSummary e) {
            return new EmployeeResponse(
                    e.id(),
                    e.nombre(),
                    e.rolOperativo(),
                    e.visible(),
                    e.tienePinRapido()
            );
        }
    }

    public record CreateEmployeeRequest(
            @NotBlank String nombre,
            @NotBlank String rol_operativo,
            String pin_rapido
    ) {
    }

    public record UpdateEmployeeRequest(
            String nombre,
            String rol_operativo,
            String pin_rapido,
            boolean limpiar_pin,
            Boolean visible
    ) {
    }

    @GetMapping
    public ResponseEntity<List<EmployeeResponse>> list(
            @RequestParam(defaultValue = "false") boolean includeHidden
    ) {
        return ResponseEntity.ok(
                manageEmployeesUseCase.listEmployees(includeHidden).stream()
                        .map(EmployeeResponse::from)
                        .toList()
        );
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<EmployeeResponse> create(@Valid @RequestBody CreateEmployeeRequest request) {
        var created = manageEmployeesUseCase.createEmployee(new ManageEmployeesUseCase.CreateEmployeeCommand(
                request.nombre(),
                request.rol_operativo(),
                request.pin_rapido()
        ));
        return ResponseEntity.status(HttpStatus.CREATED).body(EmployeeResponse.from(created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<EmployeeResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateEmployeeRequest request
    ) {
        var updated = manageEmployeesUseCase.updateEmployee(id, new ManageEmployeesUseCase.UpdateEmployeeCommand(
                request.nombre(),
                request.rol_operativo(),
                request.pin_rapido(),
                request.limpiar_pin(),
                request.visible()
        ));
        return ResponseEntity.ok(EmployeeResponse.from(updated));
    }

    @PatchMapping("/{id}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<EmployeeResponse> deactivate(@PathVariable Long id) {
        return ResponseEntity.ok(EmployeeResponse.from(manageEmployeesUseCase.deactivateEmployee(id)));
    }
}
