package com.pausa.api.subscriptions.application.service;

import com.pausa.api.auth.domain.port.out.UserRepositoryPort;
import com.pausa.api.shared.domain.exception.ResourceNotFoundException;
import com.pausa.api.shared.domain.port.out.CurrentUserPort;
import com.pausa.api.subscriptions.domain.exception.SubscriptionValidationException;
import com.pausa.api.subscriptions.domain.model.EstadoSuscripcion;
import com.pausa.api.subscriptions.domain.model.Plan;
import com.pausa.api.subscriptions.domain.model.Suscripcion;
import com.pausa.api.subscriptions.domain.model.SuscripcionHistorial;
import com.pausa.api.subscriptions.domain.port.in.ManageSubscriptionUseCase;
import com.pausa.api.subscriptions.domain.port.out.KioskSubscriptionQueryPort;
import com.pausa.api.subscriptions.domain.port.out.PlanRepositoryPort;
import com.pausa.api.subscriptions.domain.port.out.SubscriptionRepositoryPort;
import com.pausa.api.subscriptions.domain.service.SubscriptionPolicyService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class SuperAdminSubscriptionService implements ManageSubscriptionUseCase {

    private static final int MIN_RENEW_DAYS = 1;
    private static final int MAX_RENEW_DAYS = 730;
    private static final int MAX_PAGE_SIZE = 100;

    private final KioskSubscriptionQueryPort kioskQueryPort;
    private final SubscriptionRepositoryPort subscriptionRepositoryPort;
    private final PlanRepositoryPort planRepositoryPort;
    private final UserRepositoryPort userRepositoryPort;
    private final CurrentUserPort currentUserPort;
    private final SubscriptionPolicyService policyService;

    public SuperAdminSubscriptionService(
            KioskSubscriptionQueryPort kioskQueryPort,
            SubscriptionRepositoryPort subscriptionRepositoryPort,
            PlanRepositoryPort planRepositoryPort,
            UserRepositoryPort userRepositoryPort,
            CurrentUserPort currentUserPort,
            SubscriptionPolicyService policyService
    ) {
        this.kioskQueryPort = kioskQueryPort;
        this.subscriptionRepositoryPort = subscriptionRepositoryPort;
        this.planRepositoryPort = planRepositoryPort;
        this.userRepositoryPort = userRepositoryPort;
        this.currentUserPort = currentUserPort;
        this.policyService = policyService;
    }

    @Override
    public PagedKiosksView listKiosks(ListKiosksFilter filter) {
        int page = Math.max(filter.page(), 0);
        int size = filter.size() <= 0 ? 20 : Math.min(filter.size(), MAX_PAGE_SIZE);

        EstadoSuscripcion estadoFiltro = parseOptionalEstado(filter.estado());
        if (filter.venceEnDias() != null && filter.venceEnDias() < 0) {
            throw new SubscriptionValidationException(
                    "SUB_INVALID_FILTER",
                    "El filtro venceEnDias no puede ser negativo"
            );
        }
        String query = filter.q() != null ? filter.q().trim().toLowerCase(Locale.ROOT) : "";

        Instant now = Instant.now();
        Instant sevenDaysLimit = now.plus(7, ChronoUnit.DAYS);

        List<KioskSubscriptionSummary> allSummaries = kioskQueryPort.findAllKiosksWithSubscriptions().stream()
                .map(rec -> toSummary(rec, now))
                .toList();

        long activos = 0;
        long enTrial = 0;
        long enGracia = 0;
        long suspendidos = 0;
        long porVencer7d = 0;

        for (KioskSubscriptionSummary s : allSummaries) {
            switch (s.estadoEfectivo()) {
                case ACTIVA -> activos++;
                case TRIAL -> enTrial++;
                case GRACIA -> enGracia++;
                case SUSPENDIDA -> suspendidos++;
            }
            if ((s.estadoEfectivo() == EstadoSuscripcion.ACTIVA || s.estadoEfectivo() == EstadoSuscripcion.TRIAL)
                    && !s.fechaVencimiento().isAfter(sevenDaysLimit)) {
                porVencer7d++;
            }
        }

        SuperAdminKpis kpis = new SuperAdminKpis(
                allSummaries.size(),
                activos,
                enTrial,
                enGracia,
                porVencer7d,
                suspendidos
        );

        Instant venceLimit = filter.venceEnDias() != null
                ? now.plus(filter.venceEnDias(), ChronoUnit.DAYS)
                : null;

        List<KioskSubscriptionSummary> filtered = allSummaries.stream()
                .filter(s -> estadoFiltro == null || s.estadoEfectivo() == estadoFiltro)
                .filter(s -> venceLimit == null
                        || ((s.estadoEfectivo() == EstadoSuscripcion.ACTIVA
                                || s.estadoEfectivo() == EstadoSuscripcion.TRIAL)
                                && !s.fechaVencimiento().isAfter(venceLimit)))
                .filter(s -> query.isEmpty() || matchesSearch(s, query))
                .sorted(Comparator.comparing(KioskSubscriptionSummary::fechaVencimiento)
                        .thenComparing(KioskSubscriptionSummary::companyId))
                .toList();

        long totalElements = filtered.size();
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / size);
        int fromIndex = Math.min(page * size, filtered.size());
        int toIndex = Math.min(fromIndex + size, filtered.size());
        List<KioskSubscriptionSummary> pageItems = filtered.subList(fromIndex, toIndex);

        List<PlanOption> planesDisponibles = planRepositoryPort.findAllActivePlans().stream()
                .map(p -> new PlanOption(p.id(), p.codigo(), p.nombre(), p.descripcion(), p.features()))
                .toList();

        return new PagedKiosksView(pageItems, page, size, totalElements, totalPages, kpis, planesDisponibles);
    }

    @Override
    @Transactional
    public KioskSubscriptionSummary renewSubscription(Long companyId, RenewSubscriptionCommand command) {
        if (command == null || command.dias() < MIN_RENEW_DAYS || command.dias() > MAX_RENEW_DAYS) {
            throw new SubscriptionValidationException(
                    "SUB_INVALID_RENEW_DAYS",
                    "La cantidad de días a renovar debe estar entre 1 y 730"
            );
        }

        Suscripcion existing = requireSubscription(companyId);
        Instant now = Instant.now();
        Instant baseDate = existing.fechaVencimiento().isAfter(now) ? existing.fechaVencimiento() : now;
        Instant newExpiration = baseDate.plus(command.dias(), ChronoUnit.DAYS);

        Suscripcion saved = subscriptionRepositoryPort.save(new Suscripcion(
                existing.id(),
                existing.companyId(),
                existing.planId(),
                existing.plan(),
                EstadoSuscripcion.ACTIVA,
                existing.fechaInicio(),
                newExpiration,
                existing.diasGracia(),
                existing.overridesFeatures(),
                now
        ));

        subscriptionRepositoryPort.saveHistorial(new SuscripcionHistorial(
                null,
                saved.id(),
                saved.companyId(),
                SuscripcionHistorial.EVENTO_RENOVACION,
                existing.plan().codigo(),
                saved.plan().codigo(),
                command.dias(),
                trimToNull(command.referenciaPago()),
                trimToNull(command.motivo()),
                currentUserPort.getCurrentUserId(),
                now
        ));

        return reloadSummary(companyId, now);
    }

    @Override
    @Transactional
    public KioskSubscriptionSummary updatePlanAndOverrides(Long companyId, UpdatePlanCommand command) {
        if (command == null) {
            throw new SubscriptionValidationException("SUB_INVALID_PLAN_UPDATE", "Datos de actualización requeridos");
        }
        String requestedPlanCode = trimToNull(command.planCodigo());
        if (requestedPlanCode == null && command.overridesFeatures() == null) {
            throw new SubscriptionValidationException(
                    "SUB_INVALID_PLAN_UPDATE",
                    "Debe informar un plan_codigo o overrides_features para actualizar"
            );
        }

        Suscripcion existing = requireSubscription(companyId);
        Plan targetPlan = existing.plan();
        if (requestedPlanCode != null) {
            targetPlan = planRepositoryPort.findPlanByCodigo(requestedPlanCode)
                    .filter(Plan::activo)
                    .orElseThrow(() -> new SubscriptionValidationException(
                            "SUB_INVALID_PLAN",
                            "El plan '" + requestedPlanCode + "' no existe o no está activo"
                    ));
        }

        Map<String, Object> targetOverrides = command.overridesFeatures() != null
                ? sanitizeOverrides(command.overridesFeatures())
                : existing.overridesFeatures();

        boolean planChanged = !existing.plan().codigo().equalsIgnoreCase(targetPlan.codigo());
        String tipoEvento = planChanged
                ? SuscripcionHistorial.EVENTO_CAMBIO_PLAN
                : SuscripcionHistorial.EVENTO_OVERRIDE_FEATURE;

        Instant now = Instant.now();
        Suscripcion saved = subscriptionRepositoryPort.save(new Suscripcion(
                existing.id(),
                existing.companyId(),
                targetPlan.id(),
                targetPlan,
                existing.estado(),
                existing.fechaInicio(),
                existing.fechaVencimiento(),
                existing.diasGracia(),
                targetOverrides,
                now
        ));

        subscriptionRepositoryPort.saveHistorial(new SuscripcionHistorial(
                null,
                saved.id(),
                saved.companyId(),
                tipoEvento,
                existing.plan().codigo(),
                targetPlan.codigo(),
                null,
                null,
                trimToNull(command.motivo()),
                currentUserPort.getCurrentUserId(),
                now
        ));

        return reloadSummary(companyId, now);
    }

    @Override
    @Transactional
    public KioskSubscriptionSummary changeStatus(Long companyId, ChangeStatusCommand command) {
        if (command == null) {
            throw new SubscriptionValidationException("SUB_INVALID_STATUS", "Datos de cambio de estado requeridos");
        }
        String motivo = trimToNull(command.motivo());
        if (motivo == null) {
            throw new SubscriptionValidationException(
                    "SUB_MOTIVO_REQUIRED",
                    "El motivo es obligatorio para cambiar el estado de la suscripción"
            );
        }

        EstadoSuscripcion newStatus = parseRequiredEstado(command.estado());
        Suscripcion existing = requireSubscription(companyId);

        String tipoEvento = switch (newStatus) {
            case SUSPENDIDA -> SuscripcionHistorial.EVENTO_SUSPENSION;
            case GRACIA -> SuscripcionHistorial.EVENTO_GRACIA_AUTO;
            case ACTIVA, TRIAL -> SuscripcionHistorial.EVENTO_REACTIVACION;
        };

        Instant now = Instant.now();
        Suscripcion saved = subscriptionRepositoryPort.save(new Suscripcion(
                existing.id(),
                existing.companyId(),
                existing.planId(),
                existing.plan(),
                newStatus,
                existing.fechaInicio(),
                existing.fechaVencimiento(),
                existing.diasGracia(),
                existing.overridesFeatures(),
                now
        ));

        subscriptionRepositoryPort.saveHistorial(new SuscripcionHistorial(
                null,
                saved.id(),
                saved.companyId(),
                tipoEvento,
                existing.plan().codigo(),
                saved.plan().codigo(),
                null,
                null,
                motivo,
                currentUserPort.getCurrentUserId(),
                now
        ));

        return reloadSummary(companyId, now);
    }

    @Override
    public List<SubscriptionHistoryEntryView> getHistory(Long companyId) {
        requireSubscription(companyId);
        List<SuscripcionHistorial> entries = subscriptionRepositoryPort.findHistorialByCompanyId(companyId);
        Set<Long> actorIds = entries.stream()
                .map(SuscripcionHistorial::actorUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> actorNames = userRepositoryPort.findNamesByIds(actorIds);

        return entries.stream()
                .map(e -> new SubscriptionHistoryEntryView(
                        e.id(),
                        e.suscripcionId(),
                        e.companyId(),
                        e.tipoEvento(),
                        e.planAnteriorCodigo(),
                        e.planNuevoCodigo(),
                        e.diasAgregados(),
                        e.referenciaPago(),
                        e.motivo(),
                        e.actorUserId(),
                        e.actorUserId() != null ? actorNames.get(e.actorUserId()) : null,
                        e.createdAt()
                ))
                .toList();
    }

    private Suscripcion requireSubscription(Long companyId) {
        return subscriptionRepositoryPort.findByCompanyId(companyId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "SUBSCRIPTION_NOT_FOUND",
                        "No existe una suscripción para la sucursal #" + companyId
                ));
    }

    private KioskSubscriptionSummary reloadSummary(Long companyId, Instant now) {
        return kioskQueryPort.findKioskWithSubscription(companyId)
                .map(rec -> toSummary(rec, now))
                .orElseThrow(() -> new ResourceNotFoundException(
                        "SUBSCRIPTION_NOT_FOUND",
                        "No existe una suscripción para la sucursal #" + companyId
                ));
    }

    private KioskSubscriptionSummary toSummary(KioskSubscriptionQueryPort.KioskSubscriptionRecord rec, Instant now) {
        Suscripcion s = rec.suscripcion();
        SubscriptionPolicyService.SubscriptionEvaluation eval = policyService.evaluate(s, now);
        return new KioskSubscriptionSummary(
                rec.companyId(),
                rec.companyNombre(),
                rec.cuit(),
                rec.direccion(),
                rec.telefono(),
                rec.adminEmail(),
                rec.adminUsername(),
                rec.empleadosActivos(),
                s.id(),
                s.plan().codigo(),
                s.plan().nombre(),
                s.estado(),
                eval.estadoEfectivo(),
                s.fechaInicio(),
                s.fechaVencimiento(),
                s.diasGracia(),
                eval.diasRestantes(),
                eval.diasGraciaRestantes(),
                eval.soloLectura(),
                s.overridesFeatures(),
                eval.featuresEfectivas()
        );
    }

    private static boolean matchesSearch(KioskSubscriptionSummary s, String q) {
        return containsIgnoreCase(s.companyNombre(), q)
                || containsIgnoreCase(s.adminEmail(), q)
                || containsIgnoreCase(s.adminUsername(), q)
                || containsIgnoreCase(s.planCodigo(), q)
                || containsIgnoreCase(s.planNombre(), q)
                || containsIgnoreCase(s.cuit(), q);
    }

    private static boolean containsIgnoreCase(String value, String lowerNeedle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(lowerNeedle);
    }

    private static EstadoSuscripcion parseOptionalEstado(String raw) {
        String trimmed = trimToNull(raw);
        if (trimmed == null) {
            return null;
        }
        return parseRequiredEstado(trimmed);
    }

    private static EstadoSuscripcion parseRequiredEstado(String raw) {
        String trimmed = trimToNull(raw);
        if (trimmed == null) {
            throw new SubscriptionValidationException("SUB_INVALID_STATUS", "El estado de suscripción es obligatorio");
        }
        try {
            return EstadoSuscripcion.valueOf(trimmed.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new SubscriptionValidationException(
                    "SUB_INVALID_STATUS",
                    "Estado inválido '" + trimmed + "'. Valores permitidos: TRIAL, ACTIVA, GRACIA, SUSPENDIDA"
            );
        }
    }

    private static Map<String, Object> sanitizeOverrides(Map<String, Object> raw) {
        Map<String, Object> clean = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : raw.entrySet()) {
            String key = trimToNull(entry.getKey());
            if (key != null && entry.getValue() != null) {
                clean.put(key, entry.getValue());
            }
        }
        return clean;
    }

    private static String trimToNull(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
