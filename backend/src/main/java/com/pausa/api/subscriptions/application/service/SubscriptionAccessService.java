package com.pausa.api.subscriptions.application.service;

import com.pausa.api.shared.domain.exception.ResourceNotFoundException;
import com.pausa.api.shared.domain.port.out.CurrentUserPort;
import com.pausa.api.subscriptions.domain.exception.FeatureNotInPlanException;
import com.pausa.api.subscriptions.domain.exception.PlanLimitReachedException;
import com.pausa.api.subscriptions.domain.exception.SubscriptionSuspendedException;
import com.pausa.api.subscriptions.domain.model.EstadoSuscripcion;
import com.pausa.api.subscriptions.domain.model.Plan;
import com.pausa.api.subscriptions.domain.model.Suscripcion;
import com.pausa.api.subscriptions.domain.port.in.GetCurrentSubscriptionUseCase;
import com.pausa.api.subscriptions.domain.port.out.PlanRepositoryPort;
import com.pausa.api.subscriptions.domain.port.out.SubscriptionLimitPort;
import com.pausa.api.subscriptions.domain.port.out.SubscriptionRepositoryPort;
import com.pausa.api.subscriptions.domain.service.SubscriptionPolicyService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class SubscriptionAccessService implements GetCurrentSubscriptionUseCase, SubscriptionLimitPort {

    private static final Logger log = LoggerFactory.getLogger(SubscriptionAccessService.class);

    private static final String LIMIT_MAX_EMPLEADOS = "max_empleados";

    private static final Map<String, Integer> COMMERCIAL_TIER_ORDER = Map.of(
            "BASE", 1,
            "PRO", 2,
            "ONLINE", 3
    );

    private static final Map<String, String> FEATURE_DISPLAY_NAMES = Map.of(
            "catalogo_maestro", "Catálogo Maestro",
            "reportes_bi", "Reportes BI",
            "caja_fuerte_sheets", "Caja Fuerte + Google Sheets",
            "ticket_termico", "Ticket Térmico",
            "tienda_online", "Tienda Online"
    );

    private static final Map<String, String> DEFAULT_REQUIRED_PLANS = Map.of(
            "tienda_online", "ONLINE",
            "ticket_termico", "BASE"
    );

    private final SubscriptionRepositoryPort subscriptionRepositoryPort;
    private final PlanRepositoryPort planRepositoryPort;
    private final CurrentUserPort currentUserPort;
    private final SubscriptionPolicyService policyService;

    public SubscriptionAccessService(
            SubscriptionRepositoryPort subscriptionRepositoryPort,
            PlanRepositoryPort planRepositoryPort,
            CurrentUserPort currentUserPort,
            SubscriptionPolicyService policyService
    ) {
        this.subscriptionRepositoryPort = subscriptionRepositoryPort;
        this.planRepositoryPort = planRepositoryPort;
        this.currentUserPort = currentUserPort;
        this.policyService = policyService;
    }

    @Override
    public CurrentSubscriptionView getCurrentSubscription() {
        Long companyId = currentUserPort.getCurrentCompanyId();
        Suscripcion suscripcion = subscriptionRepositoryPort.findByCompanyId(companyId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "SUBSCRIPTION_NOT_FOUND",
                        "No existe una suscripción registrada para esta sucursal"
                ));

        SubscriptionPolicyService.SubscriptionEvaluation evaluation =
                policyService.evaluate(suscripcion, Instant.now());

        return new CurrentSubscriptionView(
                suscripcion.companyId(),
                suscripcion.plan().codigo(),
                suscripcion.plan().nombre(),
                evaluation.estadoEfectivo(),
                suscripcion.fechaInicio(),
                suscripcion.fechaVencimiento(),
                evaluation.diasRestantes(),
                evaluation.diasGraciaRestantes(),
                evaluation.soloLectura(),
                evaluation.featuresEfectivas()
        );
    }

    public Optional<SubscriptionPolicyService.SubscriptionEvaluation> evaluateGuardForCompany(
            Long companyId,
            boolean isWriteMethod,
            String requiredFeature,
            String explicitRequiredPlan
    ) {
        Optional<Suscripcion> maybeSub = subscriptionRepositoryPort.findByCompanyId(companyId);
        if (maybeSub.isEmpty()) {
            log.warn("No se encontró suscripción registrada para company_id={}; se permite el acceso por compatibilidad.", companyId);
            return Optional.empty();
        }

        Suscripcion suscripcion = maybeSub.get();
        SubscriptionPolicyService.SubscriptionEvaluation evaluation =
                policyService.evaluate(suscripcion, Instant.now());

        if (evaluation.estadoEfectivo() == EstadoSuscripcion.SUSPENDIDA && isWriteMethod) {
            throw new SubscriptionSuspendedException(suscripcion.fechaVencimiento());
        }

        if (requiredFeature != null && !requiredFeature.isBlank()
                && !policyService.isFeatureEnabled(suscripcion, requiredFeature)) {
            RequiredPlanInfo requiredPlan = resolveRequiredPlan(requiredFeature, explicitRequiredPlan);
            String featureName = FEATURE_DISPLAY_NAMES.getOrDefault(requiredFeature, requiredFeature);
            String message = "El módulo " + featureName + " requiere el Plan " + requiredPlan.nombre() + ".";
            throw new FeatureNotInPlanException(
                    requiredFeature,
                    suscripcion.plan().codigo(),
                    requiredPlan.codigo(),
                    message
            );
        }

        return Optional.of(evaluation);
    }

    @Override
    public void validateMaxEmployeesLimit(Long companyId, long currentActiveEmployees) {
        Optional<Suscripcion> maybeSub = subscriptionRepositoryPort.findByCompanyId(companyId);
        if (maybeSub.isEmpty()) {
            log.warn("No se encontró suscripción registrada para company_id={} al validar {}; se omite tope.",
                    companyId, LIMIT_MAX_EMPLEADOS);
            return;
        }

        Suscripcion suscripcion = maybeSub.get();
        var maybeMax = policyService.resolveLimit(suscripcion, LIMIT_MAX_EMPLEADOS);
        if (maybeMax.isPresent() && currentActiveEmployees >= maybeMax.getAsInt()) {
            int maxValue = maybeMax.getAsInt();
            throw new PlanLimitReachedException(
                    LIMIT_MAX_EMPLEADOS,
                    currentActiveEmployees,
                    maxValue,
                    "Alcanzaste el máximo de " + maxValue + " empleados activos para el Plan "
                            + suscripcion.plan().nombre() + "."
            );
        }
    }

    private RequiredPlanInfo resolveRequiredPlan(String featureKey, String explicitRequiredPlan) {
        List<Plan> activePlans = planRepositoryPort.findAllActivePlans();

        if (explicitRequiredPlan != null && !explicitRequiredPlan.isBlank()) {
            String code = explicitRequiredPlan.trim().toUpperCase();
            return activePlans.stream()
                    .filter(p -> code.equalsIgnoreCase(p.codigo()))
                    .findFirst()
                    .map(p -> new RequiredPlanInfo(p.codigo(), p.nombre()))
                    .orElseGet(() -> new RequiredPlanInfo(code, "PAUSA " + code));
        }

        return activePlans.stream()
                .filter(p -> COMMERCIAL_TIER_ORDER.containsKey(p.codigo().toUpperCase()))
                .filter(p -> Boolean.TRUE.equals(p.features().get(featureKey)))
                .min(Comparator.comparingInt(p -> COMMERCIAL_TIER_ORDER.getOrDefault(p.codigo().toUpperCase(), Integer.MAX_VALUE)))
                .map(p -> new RequiredPlanInfo(p.codigo(), p.nombre()))
                .orElseGet(() -> {
                    String fallbackCode = DEFAULT_REQUIRED_PLANS.getOrDefault(featureKey, "PRO");
                    String fallbackName = switch (fallbackCode) {
                        case "BASE" -> "PAUSA Base";
                        case "ONLINE" -> "PAUSA Online";
                        default -> "PAUSA Pro";
                    };
                    return new RequiredPlanInfo(fallbackCode, fallbackName);
                });
    }

    private record RequiredPlanInfo(String codigo, String nombre) {
    }
}
