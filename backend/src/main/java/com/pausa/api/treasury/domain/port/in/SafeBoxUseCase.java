package com.pausa.api.treasury.domain.port.in;

import com.pausa.api.treasury.domain.model.SafeBoxWithdrawal;

import java.math.BigDecimal;
import java.util.List;

public interface SafeBoxUseCase {

    record RegisterSafeBoxWithdrawalCommand(
            BigDecimal monto,
            String observaciones,
            boolean confirmarSinSaldo
    ) {
    }

    record SafeBoxListView(
            List<SafeBoxWithdrawal> retiros,
            BigDecimal totalAcumulado,
            long pendientesSync,
            long erroresSync,
            boolean googleSheetsConfigurado
    ) {
    }

    record SyncBatchResult(
            int procesados,
            int sincronizados,
            int pendientes,
            int conError,
            boolean googleSheetsConfigurado,
            String mensaje
    ) {
    }

    SafeBoxWithdrawal registerWithdrawal(RegisterSafeBoxWithdrawalCommand command);

    SafeBoxListView listWithdrawals(String syncStatusFilter, boolean soloSesionActual);

    SafeBoxWithdrawal retryWithdrawalSync(Long retiroId);

    SyncBatchResult forceSyncPendingByCurrentCompany();

    void processPendingSyncQueue();
}
