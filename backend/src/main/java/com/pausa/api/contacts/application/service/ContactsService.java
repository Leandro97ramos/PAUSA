package com.pausa.api.contacts.application.service;

import com.pausa.api.config.domain.port.out.ConfigLookupPort;
import com.pausa.api.config.domain.port.out.ConfigValidationPort;
import com.pausa.api.contacts.domain.exception.ContactsValidationException;
import com.pausa.api.contacts.domain.model.AccountMovement;
import com.pausa.api.contacts.domain.model.Customer;
import com.pausa.api.contacts.domain.model.Supplier;
import com.pausa.api.contacts.domain.port.in.ManageCustomersUseCase;
import com.pausa.api.contacts.domain.port.in.ManageSuppliersUseCase;
import com.pausa.api.contacts.domain.port.out.AccountMovementRepositoryPort;
import com.pausa.api.contacts.domain.port.out.CustomerCreditPort;
import com.pausa.api.contacts.domain.port.out.CustomerRepositoryPort;
import com.pausa.api.contacts.domain.port.out.SupplierRepositoryPort;
import com.pausa.api.contacts.domain.port.out.SupplierValidationPort;
import com.pausa.api.shared.domain.exception.ResourceNotFoundException;
import com.pausa.api.shared.domain.port.out.CurrentUserPort;
import com.pausa.api.shifts.domain.port.out.ActiveShiftPort;
import com.pausa.api.treasury.domain.port.out.ActiveCashSessionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class ContactsService implements
        ManageSuppliersUseCase,
        ManageCustomersUseCase,
        CustomerCreditPort,
        SupplierValidationPort {

    private static final String HEADER_TIPO_CLIENTE = "TIPO_CLIENTE";
    private static final String HEADER_ESTADO_CREDITO = "ESTADO_CREDITO";
    private static final String HEADER_METODOS_PAGO = "METODOS_PAGO";
    private static final String CODE_ACTIVO = "ACTIVO";
    private static final String CODE_FIADO = "FIADO";

    private final SupplierRepositoryPort supplierRepository;
    private final CustomerRepositoryPort customerRepository;
    private final AccountMovementRepositoryPort movementRepository;
    private final ConfigValidationPort configValidationPort;
    private final ConfigLookupPort configLookupPort;
    private final ActiveShiftPort activeShiftPort;
    private final ActiveCashSessionPort activeCashSessionPort;
    private final CurrentUserPort currentUserPort;

    public ContactsService(
            SupplierRepositoryPort supplierRepository,
            CustomerRepositoryPort customerRepository,
            AccountMovementRepositoryPort movementRepository,
            ConfigValidationPort configValidationPort,
            ConfigLookupPort configLookupPort,
            ActiveShiftPort activeShiftPort,
            ActiveCashSessionPort activeCashSessionPort,
            CurrentUserPort currentUserPort
    ) {
        this.supplierRepository = supplierRepository;
        this.customerRepository = customerRepository;
        this.movementRepository = movementRepository;
        this.configValidationPort = configValidationPort;
        this.configLookupPort = configLookupPort;
        this.activeShiftPort = activeShiftPort;
        this.activeCashSessionPort = activeCashSessionPort;
        this.currentUserPort = currentUserPort;
    }

    // --- Proveedores (ABM lógico sin DELETE físico — RN-GEN-02 / RN-GEN-03) ---

    @Override
    public List<Supplier> listSuppliers(String query, boolean includeHidden) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        return supplierRepository.findSuppliersByCompany(companyId, normalizeBlank(query), includeHidden);
    }

    @Override
    public Supplier getSupplierById(Long id) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        return supplierRepository.findSupplierByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "FIA_SUPPLIER_NOT_FOUND",
                        "Proveedor no encontrado: " + id
                ));
    }

    @Override
    @Transactional
    public Supplier createSupplier(CreateSupplierCommand command) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        if (command.nombre() == null || command.nombre().isBlank()) {
            throw new ContactsValidationException("FIA_SUPPLIER_NAME_REQUIRED", "El nombre del proveedor es obligatorio");
        }

        Supplier toSave = new Supplier(
                null,
                companyId,
                command.nombre().trim(),
                normalizeBlank(command.telefono()),
                normalizeBlank(command.cuit()),
                normalizeBlank(command.email()),
                normalizeBlank(command.notas()),
                true,
                Instant.now()
        );
        return supplierRepository.saveSupplier(toSave);
    }

    @Override
    @Transactional
    public Supplier updateSupplier(Long id, UpdateSupplierCommand command) {
        Supplier existing = getSupplierById(id);
        String nextNombre = command.nombre() != null ? command.nombre().trim() : existing.nombre();
        if (nextNombre.isBlank()) {
            throw new ContactsValidationException("FIA_SUPPLIER_NAME_REQUIRED", "El nombre del proveedor es obligatorio");
        }

        Supplier updated = new Supplier(
                existing.id(),
                existing.companyId(),
                nextNombre,
                command.telefono() != null ? normalizeBlank(command.telefono()) : existing.telefono(),
                command.cuit() != null ? normalizeBlank(command.cuit()) : existing.cuit(),
                command.email() != null ? normalizeBlank(command.email()) : existing.email(),
                command.notas() != null ? normalizeBlank(command.notas()) : existing.notas(),
                command.visible() != null ? command.visible() : existing.visible(),
                existing.createdAt()
        );
        return supplierRepository.saveSupplier(updated);
    }

    @Override
    @Transactional
    public Supplier deactivateSupplier(Long id) {
        Supplier existing = getSupplierById(id);
        return supplierRepository.saveSupplier(new Supplier(
                existing.id(),
                existing.companyId(),
                existing.nombre(),
                existing.telefono(),
                existing.cuit(),
                existing.email(),
                existing.notas(),
                false,
                existing.createdAt()
        ));
    }

    // --- Clientes y Cuenta Corriente / Fiados (RN-FIA-01..02, RN-POS-04) ---

    @Override
    public List<Customer> listCustomers(String query, boolean soloConDeuda, boolean includeHidden) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        return customerRepository.findCustomersByCompany(companyId, normalizeBlank(query), soloConDeuda, includeHidden)
                .stream()
                .map(this::enrichCustomerCatalogNames)
                .toList();
    }

    @Override
    public Customer getCustomerById(Long id) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        return enrichCustomerCatalogNames(requireCustomer(id, companyId));
    }

    @Override
    @Transactional
    public Customer createCustomer(CreateCustomerCommand command) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        if (command.nombre() == null || command.nombre().isBlank()) {
            throw new ContactsValidationException("FIA_CLIENT_NAME_REQUIRED", "El nombre del cliente es obligatorio");
        }

        BigDecimal limite = command.limiteCredito() != null
                ? command.limiteCredito().setScale(4, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        if (limite.compareTo(BigDecimal.ZERO) < 0) {
            throw new ContactsValidationException(
                    "FIA_INVALID_CREDIT_LIMIT",
                    "El límite de crédito no puede ser negativo"
            );
        }

        if (command.tipoClienteConfigId() != null) {
            configValidationPort.validateDetailBelongsToHeader(
                    command.tipoClienteConfigId(), HEADER_TIPO_CLIENTE, companyId
            );
        }

        Long estadoCreditoId = command.estadoCreditoConfigId();
        if (estadoCreditoId != null) {
            configValidationPort.validateDetailBelongsToHeader(
                    estadoCreditoId, HEADER_ESTADO_CREDITO, companyId
            );
        } else {
            estadoCreditoId = configLookupPort
                    .findDetailByHeaderAndCode(HEADER_ESTADO_CREDITO, CODE_ACTIVO, companyId)
                    .map(ConfigLookupPort.ConfigDetailSummary::id)
                    .orElse(null);
        }

        Instant now = Instant.now();
        Customer saved = customerRepository.saveCustomer(new Customer(
                null,
                companyId,
                command.nombre().trim(),
                normalizeBlank(command.telefono()),
                command.tipoClienteConfigId(),
                null,
                estadoCreditoId,
                null,
                null,
                limite,
                BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP),
                true,
                now,
                now
        ));
        return enrichCustomerCatalogNames(saved);
    }

    @Override
    @Transactional
    public Customer updateCustomer(Long id, UpdateCustomerCommand command) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        Customer existing = requireCustomer(id, companyId);

        String nextNombre = command.nombre() != null ? command.nombre().trim() : existing.nombre();
        if (nextNombre.isBlank()) {
            throw new ContactsValidationException("FIA_CLIENT_NAME_REQUIRED", "El nombre del cliente es obligatorio");
        }

        BigDecimal nextLimite = command.limiteCredito() != null
                ? command.limiteCredito().setScale(4, RoundingMode.HALF_UP)
                : existing.limiteCredito();
        if (nextLimite.compareTo(BigDecimal.ZERO) < 0) {
            throw new ContactsValidationException(
                    "FIA_INVALID_CREDIT_LIMIT",
                    "El límite de crédito no puede ser negativo"
            );
        }

        Long nextTipoId = command.tipoClienteConfigId() != null
                ? command.tipoClienteConfigId()
                : existing.tipoClienteConfigId();
        if (command.tipoClienteConfigId() != null) {
            configValidationPort.validateDetailBelongsToHeader(nextTipoId, HEADER_TIPO_CLIENTE, companyId);
        }

        Long nextEstadoId = command.estadoCreditoConfigId() != null
                ? command.estadoCreditoConfigId()
                : existing.estadoCreditoConfigId();
        if (command.estadoCreditoConfigId() != null) {
            configValidationPort.validateDetailBelongsToHeader(nextEstadoId, HEADER_ESTADO_CREDITO, companyId);
        }

        Customer saved = customerRepository.saveCustomer(new Customer(
                existing.id(),
                existing.companyId(),
                nextNombre,
                command.telefono() != null ? normalizeBlank(command.telefono()) : existing.telefono(),
                nextTipoId,
                null,
                nextEstadoId,
                null,
                null,
                nextLimite,
                existing.saldoActual(), // RN-FIA-01: saldo_actual solo cambia vía movimientos del libro mayor
                command.visible() != null ? command.visible() : existing.visible(),
                existing.createdAt(),
                Instant.now()
        ));
        return enrichCustomerCatalogNames(saved);
    }

    @Override
    @Transactional
    public Customer deactivateCustomer(Long id) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        Customer existing = requireCustomer(id, companyId);
        Customer saved = customerRepository.saveCustomer(new Customer(
                existing.id(),
                existing.companyId(),
                existing.nombre(),
                existing.telefono(),
                existing.tipoClienteConfigId(),
                null,
                existing.estadoCreditoConfigId(),
                null,
                null,
                existing.limiteCredito(),
                existing.saldoActual(),
                false,
                existing.createdAt(),
                Instant.now()
        ));
        return enrichCustomerCatalogNames(saved);
    }

    @Override
    public List<AccountMovement> listMovements(Long customerId) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        requireCustomer(customerId, companyId);
        return movementRepository.findByClienteIdOrderByFechaDesc(customerId).stream()
                .map(this::enrichMovementMethod)
                .toList();
    }

    @Override
    @Transactional
    public AccountPaymentResult registerPayment(Long customerId, RegisterAccountPaymentCommand command) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        Long userId = currentUserPort.getCurrentUserId();

        // RN-TUR-01 & RN-FIA-02: Requiere turno ABIERTO y asociar al caja_sesion_id activo
        var activeShift = activeShiftPort.requireOpenShift(companyId, userId);
        Long cajaSesionId = activeCashSessionPort.requireOpenCashSessionIdByTurno(activeShift.turnoId());

        if (command.monto() == null || command.monto().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ContactsValidationException("FIA_INVALID_PAYMENT_AMOUNT", "El monto del abono debe ser mayor a cero");
        }
        if (command.metodoPagoConfigId() == null) {
            throw new ContactsValidationException("FIA_PAYMENT_METHOD_REQUIRED", "El medio de pago es obligatorio");
        }

        configValidationPort.validateDetailBelongsToHeader(
                command.metodoPagoConfigId(), HEADER_METODOS_PAGO, companyId
        );
        var metodoSummary = configLookupPort.findDetailSummaryById(command.metodoPagoConfigId())
                .orElseThrow(() -> new ContactsValidationException(
                        "FIA_PAYMENT_METHOD_NOT_FOUND",
                        "Medio de pago no encontrado: " + command.metodoPagoConfigId()
                ));

        if (CODE_FIADO.equalsIgnoreCase(metodoSummary.code())) {
            throw new ContactsValidationException(
                    "FIA_PAYMENT_METHOD_CANNOT_BE_FIADO",
                    "No se puede cancelar deuda de cuenta corriente utilizando el método FIADO"
            );
        }

        Customer existing = requireCustomer(customerId, companyId);
        BigDecimal monto = command.monto().setScale(4, RoundingMode.HALF_UP);
        Instant now = Instant.now();

        String desc = (command.descripcion() != null && !command.descripcion().isBlank())
                ? command.descripcion().trim()
                : "Abono en cuenta corriente (" + metodoSummary.name() + ")";

        // RN-FIA-01: ABONO resta deuda en cuenta_corriente_movimientos y actualiza clientes.saldo_actual en la misma transacción
        AccountMovement savedMovement = movementRepository.save(new AccountMovement(
                null,
                existing.id(),
                null,
                cajaSesionId,
                metodoSummary.id(),
                metodoSummary.code(),
                metodoSummary.name(),
                userId,
                AccountMovement.MovementType.ABONO,
                monto,
                desc,
                now
        ));

        BigDecimal newBalance = existing.saldoActual().subtract(monto).setScale(4, RoundingMode.HALF_UP);
        Customer updatedCustomer = customerRepository.saveCustomer(new Customer(
                existing.id(),
                existing.companyId(),
                existing.nombre(),
                existing.telefono(),
                existing.tipoClienteConfigId(),
                null,
                existing.estadoCreditoConfigId(),
                null,
                null,
                existing.limiteCredito(),
                newBalance,
                existing.visible(),
                existing.createdAt(),
                now
        ));

        return new AccountPaymentResult(
                enrichCustomerCatalogNames(updatedCustomer),
                enrichMovementMethod(savedMovement)
        );
    }

    @Override
    public void validateSupplierBelongsToCompany(Long supplierId, Long companyId) {
        Supplier supplier = supplierRepository.findSupplierByIdAndCompanyId(supplierId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "FIA_SUPPLIER_NOT_FOUND",
                        "Proveedor no encontrado: " + supplierId
                ));
        if (!supplier.visible()) {
            throw new ContactsValidationException(
                    "FIA_SUPPLIER_INACTIVE",
                    "El proveedor '" + supplier.nombre() + "' se encuentra desactivado"
            );
        }
    }

    // --- CustomerCreditPort consumido por Sales / POS (RN-POS-04, RN-POS-06, RN-FIA-01) ---

    @Override
    public void validateCustomerBelongsToCompany(Long companyId, Long clienteId) {
        Customer customer = requireCustomer(clienteId, companyId);
        if (!customer.visible()) {
            throw new ContactsValidationException(
                    "FIA_CLIENT_INACTIVE",
                    "El cliente '" + customer.nombre() + "' se encuentra dado de baja"
            );
        }
    }

    @Override
    @Transactional
    public void validateAndRegisterCharge(
            Long companyId,
            Long clienteId,
            Long ventaId,
            Long userId,
            BigDecimal montoFiado
    ) {
        if (clienteId == null) {
            throw new ContactsValidationException(
                    "FIA_CLIENT_REQUIRED",
                    "Las ventas en Cuenta Corriente exigen cliente asociado (RN-POS-04)"
            );
        }
        if (montoFiado == null || montoFiado.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ContactsValidationException("FIA_INVALID_CHARGE_AMOUNT", "El monto fiado debe ser mayor a cero");
        }

        Customer customer = enrichCustomerCatalogNames(requireCustomer(clienteId, companyId));
        BigDecimal monto = montoFiado.setScale(4, RoundingMode.HALF_UP);

        if (!customer.visible()) {
            throw new ContactsValidationException(
                    "FIA_CLIENT_INACTIVE",
                    "El cliente '" + customer.nombre() + "' se encuentra dado de baja (RN-POS-04)"
            );
        }

        if (!customer.isCreditActive()) {
            throw new ContactsValidationException(
                    "FIA_CREDIT_NOT_ACTIVE",
                    "El cliente '" + customer.nombre() + "' no tiene crédito ACTIVO (estado actual: "
                            + (customer.estadoCreditoNombre() != null ? customer.estadoCreditoNombre() : "SIN_CREDITO")
                            + ") — RN-POS-04"
            );
        }

        if (!customer.hasAvailableCredit(monto)) {
            BigDecimal proyectado = customer.saldoActual().add(monto).setScale(2, RoundingMode.HALF_UP);
            BigDecimal limite = customer.limiteCredito().setScale(2, RoundingMode.HALF_UP);
            throw new ContactsValidationException(
                    "FIA_CREDIT_LIMIT_EXCEEDED",
                    "Límite de crédito excedido para '" + customer.nombre()
                            + "': saldo resultante $" + proyectado + " supera el límite autorizado de $" + limite
                            + " (RN-POS-04)"
            );
        }

        Instant now = Instant.now();
        movementRepository.save(new AccountMovement(
                null,
                customer.id(),
                ventaId,
                null,
                null,
                null,
                null,
                userId,
                AccountMovement.MovementType.CARGO,
                monto,
                "Cargo por venta POS #" + ventaId,
                now
        ));

        BigDecimal newBalance = customer.saldoActual().add(monto).setScale(4, RoundingMode.HALF_UP);
        customerRepository.saveCustomer(new Customer(
                customer.id(),
                customer.companyId(),
                customer.nombre(),
                customer.telefono(),
                customer.tipoClienteConfigId(),
                null,
                customer.estadoCreditoConfigId(),
                null,
                null,
                customer.limiteCredito(),
                newBalance,
                customer.visible(),
                customer.createdAt(),
                now
        ));
    }

    @Override
    @Transactional
    public void registerRefundCreditNote(
            Long companyId,
            Long clienteId,
            Long ventaId,
            Long userId,
            BigDecimal montoAbono
    ) {
        Customer customer = requireCustomer(clienteId, companyId);
        BigDecimal monto = montoAbono.setScale(4, RoundingMode.HALF_UP);
        Instant now = Instant.now();

        movementRepository.save(new AccountMovement(
                null,
                customer.id(),
                ventaId,
                null,
                null,
                null,
                null,
                userId,
                AccountMovement.MovementType.ABONO,
                monto,
                "Abono por devolución de venta POS #" + ventaId,
                now
        ));

        BigDecimal newBalance = customer.saldoActual().subtract(monto).setScale(4, RoundingMode.HALF_UP);
        customerRepository.saveCustomer(new Customer(
                customer.id(),
                customer.companyId(),
                customer.nombre(),
                customer.telefono(),
                customer.tipoClienteConfigId(),
                null,
                customer.estadoCreditoConfigId(),
                null,
                null,
                customer.limiteCredito(),
                newBalance,
                customer.visible(),
                customer.createdAt(),
                now
        ));
    }

    private Customer requireCustomer(Long id, Long companyId) {
        return customerRepository.findCustomerByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "FIA_CLIENT_NOT_FOUND",
                        "Cliente no encontrado: " + id
                ));
    }

    private Customer enrichCustomerCatalogNames(Customer c) {
        String tipoNombre = configLookupPort.findDetailNameById(c.tipoClienteConfigId()).orElse(null);
        var estadoSummary = configLookupPort.findDetailSummaryById(c.estadoCreditoConfigId()).orElse(null);
        return new Customer(
                c.id(),
                c.companyId(),
                c.nombre(),
                c.telefono(),
                c.tipoClienteConfigId(),
                tipoNombre,
                c.estadoCreditoConfigId(),
                estadoSummary != null ? estadoSummary.code() : c.estadoCreditoCodigo(),
                estadoSummary != null ? estadoSummary.name() : c.estadoCreditoNombre(),
                c.limiteCredito(),
                c.saldoActual(),
                c.visible(),
                c.createdAt(),
                c.updatedAt()
        );
    }

    private AccountMovement enrichMovementMethod(AccountMovement m) {
        if (m.metodoPagoConfigId() == null) {
            return m;
        }
        var summary = configLookupPort.findDetailSummaryById(m.metodoPagoConfigId()).orElse(null);
        return new AccountMovement(
                m.id(),
                m.clienteId(),
                m.ventaId(),
                m.cajaSesionId(),
                m.metodoPagoConfigId(),
                summary != null ? summary.code() : m.metodoPagoCodigo(),
                summary != null ? summary.name() : m.metodoPagoNombre(),
                m.userId(),
                m.tipoMovimiento(),
                m.monto(),
                m.descripcion(),
                m.fecha()
        );
    }

    private static String normalizeBlank(String s) {
        if (s == null || s.isBlank()) {
            return null;
        }
        return s.trim();
    }
}
