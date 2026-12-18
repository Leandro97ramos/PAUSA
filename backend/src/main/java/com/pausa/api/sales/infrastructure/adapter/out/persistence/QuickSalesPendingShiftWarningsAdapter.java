package com.pausa.api.sales.infrastructure.adapter.out.persistence;

import com.pausa.api.sales.domain.port.out.QuickSaleRepositoryPort;
import com.pausa.api.shifts.domain.port.out.PendingShiftWarningsPort;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Informa al cierre de turno (01.3) la cantidad real de artículos rápidos F10
 * en estado EN_ESPERA como advertencia no bloqueante (RN-TUR-05).
 */
@Component
public class QuickSalesPendingShiftWarningsAdapter implements PendingShiftWarningsPort {

    private final QuickSaleRepositoryPort quickSaleRepository;

    public QuickSalesPendingShiftWarningsAdapter(QuickSaleRepositoryPort quickSaleRepository) {
        this.quickSaleRepository = quickSaleRepository;
    }

    @Override
    public List<String> findPendingWarnings(Long companyId, Long turnoId) {
        long pendingCount = quickSaleRepository.countPendingByCompanyId(companyId);
        if (pendingCount <= 0) {
            return List.of();
        }
        return List.of(
                "Hay " + pendingCount + " artículo(s) rápido(s) F10 en estado EN_ESPERA pendientes de conciliar."
        );
    }
}
