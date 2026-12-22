package com.pausa.api.contacts.infrastructure.adapter.in.web;

import com.pausa.api.contacts.domain.model.Supplier;
import com.pausa.api.contacts.domain.port.in.ManageSuppliersUseCase;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1/proveedores")
public class SupplierController {

    private final ManageSuppliersUseCase manageSuppliersUseCase;

    public SupplierController(ManageSuppliersUseCase manageSuppliersUseCase) {
        this.manageSuppliersUseCase = manageSuppliersUseCase;
    }

    public record CreateSupplierRequest(
            @NotBlank @Size(max = 255) String nombre,
            @Size(max = 50) String telefono,
            @Size(max = 20) String cuit,
            @Size(max = 150) String email,
            String notas
    ) {
    }

    public record UpdateSupplierRequest(
            @Size(max = 255) String nombre,
            @Size(max = 50) String telefono,
            @Size(max = 20) String cuit,
            @Size(max = 150) String email,
            String notas,
            Boolean visible
    ) {
    }

    public record SupplierResponse(
            Long id,
            Long company_id,
            String nombre,
            String telefono,
            String cuit,
            String email,
            String notas,
            boolean visible,
            Instant created_at
    ) {
        static SupplierResponse from(Supplier s) {
            return new SupplierResponse(
                    s.id(),
                    s.companyId(),
                    s.nombre(),
                    s.telefono(),
                    s.cuit(),
                    s.email(),
                    s.notas(),
                    s.visible(),
                    s.createdAt()
            );
        }
    }

    @GetMapping
    public ResponseEntity<List<SupplierResponse>> list(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "false") boolean includeHidden
    ) {
        List<SupplierResponse> items = manageSuppliersUseCase.listSuppliers(q, includeHidden).stream()
                .map(SupplierResponse::from)
                .toList();
        return ResponseEntity.ok(items);
    }

    @GetMapping("/{id}")
    public ResponseEntity<SupplierResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(SupplierResponse.from(manageSuppliersUseCase.getSupplierById(id)));
    }

    @PostMapping
    public ResponseEntity<SupplierResponse> create(@Valid @RequestBody CreateSupplierRequest request) {
        Supplier created = manageSuppliersUseCase.createSupplier(new ManageSuppliersUseCase.CreateSupplierCommand(
                request.nombre(),
                request.telefono(),
                request.cuit(),
                request.email(),
                request.notas()
        ));
        return ResponseEntity.status(HttpStatus.CREATED).body(SupplierResponse.from(created));
    }

    @PutMapping("/{id}")
    public ResponseEntity<SupplierResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateSupplierRequest request
    ) {
        Supplier updated = manageSuppliersUseCase.updateSupplier(id, new ManageSuppliersUseCase.UpdateSupplierCommand(
                request.nombre(),
                request.telefono(),
                request.cuit(),
                request.email(),
                request.notas(),
                request.visible()
        ));
        return ResponseEntity.ok(SupplierResponse.from(updated));
    }

    @PatchMapping("/{id}/deactivate")
    public ResponseEntity<SupplierResponse> deactivate(@PathVariable Long id) {
        return ResponseEntity.ok(SupplierResponse.from(manageSuppliersUseCase.deactivateSupplier(id)));
    }
}
