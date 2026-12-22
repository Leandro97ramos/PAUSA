package com.pausa.api.contacts.infrastructure.adapter.out.persistence;

import com.pausa.api.contacts.domain.model.AccountMovement;
import com.pausa.api.contacts.domain.model.Customer;
import com.pausa.api.contacts.domain.model.Supplier;
import com.pausa.api.contacts.domain.port.out.AccountMovementRepositoryPort;
import com.pausa.api.contacts.domain.port.out.CustomerRepositoryPort;
import com.pausa.api.contacts.domain.port.out.SupplierRepositoryPort;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Component
public class ContactsPersistenceAdapter implements
        SupplierRepositoryPort,
        CustomerRepositoryPort,
        AccountMovementRepositoryPort {

    private final SupplierJpaRepository supplierRepository;
    private final CustomerJpaRepository customerRepository;
    private final AccountMovementJpaRepository movementRepository;

    public ContactsPersistenceAdapter(
            SupplierJpaRepository supplierRepository,
            CustomerJpaRepository customerRepository,
            AccountMovementJpaRepository movementRepository
    ) {
        this.supplierRepository = supplierRepository;
        this.customerRepository = customerRepository;
        this.movementRepository = movementRepository;
    }

    @Override
    public List<Supplier> findSuppliersByCompany(Long companyId, String query, boolean includeHidden) {
        return supplierRepository.search(companyId, query, includeHidden).stream()
                .map(this::toSupplierDomain)
                .toList();
    }

    @Override
    public Optional<Supplier> findSupplierByIdAndCompanyId(Long id, Long companyId) {
        return supplierRepository.findByIdAndCompanyId(id, companyId).map(this::toSupplierDomain);
    }

    @Override
    public Supplier saveSupplier(Supplier s) {
        SupplierEntity entity = s.id() != null
                ? supplierRepository.findById(s.id()).orElseGet(SupplierEntity::new)
                : new SupplierEntity();
        entity.setCompanyId(s.companyId());
        entity.setNombre(s.nombre());
        entity.setTelefono(s.telefono());
        entity.setCuit(s.cuit());
        entity.setEmail(s.email());
        entity.setNotas(s.notas());
        entity.setVisible(s.visible());
        entity.setCreatedAt(s.createdAt() != null ? s.createdAt() : Instant.now());
        return toSupplierDomain(supplierRepository.save(entity));
    }

    @Override
    public List<Customer> findCustomersByCompany(Long companyId, String query, boolean soloConDeuda, boolean includeHidden) {
        return customerRepository.search(companyId, query, soloConDeuda, includeHidden).stream()
                .map(this::toCustomerDomain)
                .toList();
    }

    @Override
    public Optional<Customer> findCustomerByIdAndCompanyId(Long id, Long companyId) {
        return customerRepository.findByIdAndCompanyId(id, companyId).map(this::toCustomerDomain);
    }

    @Override
    public Customer saveCustomer(Customer c) {
        CustomerEntity entity = c.id() != null
                ? customerRepository.findById(c.id()).orElseGet(CustomerEntity::new)
                : new CustomerEntity();
        entity.setCompanyId(c.companyId());
        entity.setNombre(c.nombre());
        entity.setTelefono(c.telefono());
        entity.setTipoClienteConfigId(c.tipoClienteConfigId());
        entity.setEstadoCreditoConfigId(c.estadoCreditoConfigId());
        entity.setLimiteCredito(c.limiteCredito());
        entity.setSaldoActual(c.saldoActual());
        entity.setVisible(c.visible());
        entity.setCreatedAt(c.createdAt() != null ? c.createdAt() : Instant.now());
        entity.setUpdatedAt(c.updatedAt() != null ? c.updatedAt() : Instant.now());
        return toCustomerDomain(customerRepository.save(entity));
    }

    @Override
    public List<AccountMovement> findByClienteIdOrderByFechaDesc(Long clienteId) {
        return movementRepository.findAllByClienteIdOrderByFechaDescIdDesc(clienteId).stream()
                .map(this::toMovementDomain)
                .toList();
    }

    @Override
    public AccountMovement save(AccountMovement m) {
        AccountMovementEntity entity = new AccountMovementEntity();
        entity.setClienteId(m.clienteId());
        entity.setVentaId(m.ventaId());
        entity.setCajaSesionId(m.cajaSesionId());
        entity.setMetodoPagoConfigId(m.metodoPagoConfigId());
        entity.setUserId(m.userId());
        entity.setTipoMovimiento(m.tipoMovimiento().name());
        entity.setMonto(m.monto());
        entity.setDescripcion(m.descripcion());
        entity.setFecha(m.fecha() != null ? m.fecha() : Instant.now());
        return toMovementDomain(movementRepository.save(entity));
    }

    private Supplier toSupplierDomain(SupplierEntity e) {
        return new Supplier(
                e.getId(),
                e.getCompanyId(),
                e.getNombre(),
                e.getTelefono(),
                e.getCuit(),
                e.getEmail(),
                e.getNotas(),
                e.isVisible(),
                e.getCreatedAt()
        );
    }

    private Customer toCustomerDomain(CustomerEntity e) {
        return new Customer(
                e.getId(),
                e.getCompanyId(),
                e.getNombre(),
                e.getTelefono(),
                e.getTipoClienteConfigId(),
                null,
                e.getEstadoCreditoConfigId(),
                null,
                null,
                e.getLimiteCredito(),
                e.getSaldoActual(),
                e.isVisible(),
                e.getCreatedAt(),
                e.getUpdatedAt()
        );
    }

    private AccountMovement toMovementDomain(AccountMovementEntity e) {
        return new AccountMovement(
                e.getId(),
                e.getClienteId(),
                e.getVentaId(),
                e.getCajaSesionId(),
                e.getMetodoPagoConfigId(),
                null,
                null,
                e.getUserId(),
                AccountMovement.MovementType.valueOf(e.getTipoMovimiento()),
                e.getMonto(),
                e.getDescripcion(),
                e.getFecha()
        );
    }
}
