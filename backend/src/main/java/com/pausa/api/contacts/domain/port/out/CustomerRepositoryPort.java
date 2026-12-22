package com.pausa.api.contacts.domain.port.out;

import com.pausa.api.contacts.domain.model.Customer;

import java.util.List;
import java.util.Optional;

public interface CustomerRepositoryPort {

    List<Customer> findCustomersByCompany(Long companyId, String query, boolean soloConDeuda, boolean includeHidden);

    Optional<Customer> findCustomerByIdAndCompanyId(Long id, Long companyId);

    Customer saveCustomer(Customer customer);
}
