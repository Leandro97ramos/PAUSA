package com.pausa.api.contacts.infrastructure.adapter.in.web;

import com.pausa.api.contacts.domain.model.AccountMovement;
import com.pausa.api.contacts.domain.model.Customer;
import com.pausa.api.contacts.domain.port.in.ManageCustomersUseCase;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1/clientes")
public class CustomerController {

    private final ManageCustomersUseCase manageCustomersUseCase;

    public CustomerController(ManageCustomersUseCase manageCustomersUseCase) {
        this.manageCustomersUseCase = manageCustomersUseCase;
    }

    public record CreateCustomerRequest(
            @NotBlank @Size(max = 255) String nombre,
            @Size(max = 50) String telefono,
            Long tipo_cliente_config_id,
            Long estado_credito_config_id,
            @DecimalMin("0.00") BigDecimal limite_credito
    ) {
    }

    public record UpdateCustomerRequest(
            @Size(max = 255) String nombre,
            @Size(max = 50) String telefono,
            Long tipo_cliente_config_id,
            Long estado_credito_config_id,
            @DecimalMin("0.00") BigDecimal limite_credito,
            Boolean visible
    ) {
    }

    public record RegisterAccountPaymentRequest(
            @NotNull @DecimalMin(value = "0.01", message = "El monto debe ser mayor a 0") BigDecimal monto,
            @NotNull Long metodo_pago_config_id,
            String descripcion
    ) {
    }

    public record CustomerResponse(
            Long id,
            Long company_id,
            String nombre,
            String telefono,
            Long tipo_cliente_config_id,
            String tipo_cliente_nombre,
            Long estado_credito_config_id,
            String estado_credito_codigo,
            String estado_credito_nombre,
            BigDecimal limite_credito,
            BigDecimal saldo_actual,
            BigDecimal credito_disponible,
            boolean credito_activo,
            boolean visible,
            Instant created_at,
            Instant updated_at
    ) {
        static CustomerResponse from(Customer c) {
            return new CustomerResponse(
                    c.id(),
                    c.companyId(),
                    c.nombre(),
                    c.telefono(),
                    c.tipoClienteConfigId(),
                    c.tipoClienteNombre(),
                    c.estadoCreditoConfigId(),
                    c.estadoCreditoCodigo(),
                    c.estadoCreditoNombre(),
                    c.limiteCredito(),
                    c.saldoActual(),
                    c.creditoDisponible(),
                    c.isCreditActive(),
                    c.visible(),
                    c.createdAt(),
                    c.updatedAt()
            );
        }
    }

    public record AccountMovementResponse(
            Long id,
            Long cliente_id,
            Long venta_id,
            Long caja_sesion_id,
            Long metodo_pago_config_id,
            String metodo_pago_codigo,
            String metodo_pago_nombre,
            Long user_id,
            String tipo_movimiento,
            BigDecimal monto,
            String descripcion,
            Instant fecha
    ) {
        static AccountMovementResponse from(AccountMovement m) {
            return new AccountMovementResponse(
                    m.id(),
                    m.clienteId(),
                    m.ventaId(),
                    m.cajaSesionId(),
                    m.metodoPagoConfigId(),
                    m.metodoPagoCodigo(),
                    m.metodoPagoNombre(),
                    m.userId(),
                    m.tipoMovimiento().name(),
                    m.monto(),
                    m.descripcion(),
                    m.fecha()
            );
        }
    }

    public record AccountPaymentResponse(
            CustomerResponse cliente,
            AccountMovementResponse movimiento
    ) {
    }

    @GetMapping
    public ResponseEntity<List<CustomerResponse>> list(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "false") boolean soloConDeuda,
            @RequestParam(defaultValue = "false") boolean includeHidden
    ) {
        List<CustomerResponse> items = manageCustomersUseCase.listCustomers(q, soloConDeuda, includeHidden).stream()
                .map(CustomerResponse::from)
                .toList();
        return ResponseEntity.ok(items);
    }

    @GetMapping("/{id}")
    public ResponseEntity<CustomerResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(CustomerResponse.from(manageCustomersUseCase.getCustomerById(id)));
    }

    @PostMapping
    public ResponseEntity<CustomerResponse> create(@Valid @RequestBody CreateCustomerRequest request) {
        Customer created = manageCustomersUseCase.createCustomer(new ManageCustomersUseCase.CreateCustomerCommand(
                request.nombre(),
                request.telefono(),
                request.tipo_cliente_config_id(),
                request.estado_credito_config_id(),
                request.limite_credito()
        ));
        return ResponseEntity.status(HttpStatus.CREATED).body(CustomerResponse.from(created));
    }

    @PutMapping("/{id}")
    public ResponseEntity<CustomerResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateCustomerRequest request
    ) {
        Customer updated = manageCustomersUseCase.updateCustomer(id, new ManageCustomersUseCase.UpdateCustomerCommand(
                request.nombre(),
                request.telefono(),
                request.tipo_cliente_config_id(),
                request.estado_credito_config_id(),
                request.limite_credito(),
                request.visible()
        ));
        return ResponseEntity.ok(CustomerResponse.from(updated));
    }

    @PatchMapping("/{id}/deactivate")
    public ResponseEntity<CustomerResponse> deactivate(@PathVariable Long id) {
        return ResponseEntity.ok(CustomerResponse.from(manageCustomersUseCase.deactivateCustomer(id)));
    }

    @GetMapping("/{id}/movimientos")
    public ResponseEntity<List<AccountMovementResponse>> listMovements(@PathVariable Long id) {
        List<AccountMovementResponse> items = manageCustomersUseCase.listMovements(id).stream()
                .map(AccountMovementResponse::from)
                .toList();
        return ResponseEntity.ok(items);
    }

    @PostMapping("/{id}/pagos")
    public ResponseEntity<AccountPaymentResponse> registerPayment(
            @PathVariable Long id,
            @Valid @RequestBody RegisterAccountPaymentRequest request
    ) {
        var result = manageCustomersUseCase.registerPayment(
                id,
                new ManageCustomersUseCase.RegisterAccountPaymentCommand(
                        request.monto(),
                        request.metodo_pago_config_id(),
                        request.descripcion()
                )
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(new AccountPaymentResponse(
                CustomerResponse.from(result.customer()),
                AccountMovementResponse.from(result.movement())
        ));
    }
}
