package com.pausa.api.treasury.infrastructure.scheduler;

import com.pausa.api.treasury.domain.port.in.SafeBoxUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Job en segundo plano para procesar de forma idempotente la cola PENDIENTE_SYNC hacia Google Sheets (RN-CAJ-05).
 */
@Component
@ConditionalOnProperty(name = "pausa.safebox.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class SafeBoxSyncScheduler {

    private static final Logger log = LoggerFactory.getLogger(SafeBoxSyncScheduler.class);

    private final SafeBoxUseCase safeBoxUseCase;

    public SafeBoxSyncScheduler(SafeBoxUseCase safeBoxUseCase) {
        this.safeBoxUseCase = safeBoxUseCase;
    }

    @Scheduled(fixedDelayString = "${pausa.safebox.google-sheets.sync-interval-ms:60000}")
    public void runPendingSyncJob() {
        try {
            safeBoxUseCase.processPendingSyncQueue();
        } catch (Exception ex) {
            log.warn("Error inesperado en SafeBoxSyncScheduler: {}", ex.getMessage());
        }
    }

    @Configuration
    @EnableScheduling
    @ConditionalOnProperty(name = "pausa.safebox.scheduler.enabled", havingValue = "true", matchIfMissing = true)
    static class SchedulingEnableConfig {
    }
}
