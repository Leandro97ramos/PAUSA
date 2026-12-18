package com.pausa.api.treasury.domain.port.out;

import com.pausa.api.treasury.domain.model.CashSession;

import java.util.Optional;

public interface CashSessionRepositoryPort {

    Optional<CashSession> findByTurnoId(Long turnoId);

    Optional<CashSession> findById(Long id);

    CashSession save(CashSession session);
}
