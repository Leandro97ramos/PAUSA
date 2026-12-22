package com.pausa.api.contacts.domain.port.in;

import com.pausa.api.contacts.domain.model.AccountMovement;
import com.pausa.api.contacts.domain.model.Customer;

import java.math.BigDecimal;
import java.util.List;

public interface ManageCustomersUseCase {

    record CreateCustomerCommand(
            String nombre,
            String telefono,
            Long tipoClienteConfigId,
            Long estadoCreditoConfigId,
            BigDecimal limiteCredito
    ) {
    }

    record UpdateCustomerCommand(
            String nombre,
            String telefono,
            Long tipoClienteConfigId,
            Long estadoCreditoConfigId,
            BigDecimal limiteCredito,
            Boolean visible
    ) {
    }

    record RegisterAccountPaymentCommand(
            BigDecimal monto,
            Long metodoPagoConfigId,
            String descripcion
    ) {
    }

    record AccountPaymentResult(
            Customer customer,
            AccountMovement movement
    ) {
    }

    List<Customer> listCustomers(String query, boolean soloConDeuda, boolean includeHidden);

    Customer getCustomerById(Long id);

    Customer createCustomer(CreateCustomerCommand command);

    Customer updateCustomer(Long id, UpdateCustomerCommand command);

    Customer deactivateCustomer(Long id);

    List<AccountMovement> listMovements(Long customerId);

    AccountPaymentResult registerPayment(Long customerId, RegisterAccountPaymentCommand command);
}
