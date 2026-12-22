package com.pausa.api.contacts.domain.port.out;

import com.pausa.api.contacts.domain.model.AccountMovement;

import java.util.List;

public interface AccountMovementRepositoryPort {

    List<AccountMovement> findByClienteIdOrderByFechaDesc(Long clienteId);

    AccountMovement save(AccountMovement movement);
}
