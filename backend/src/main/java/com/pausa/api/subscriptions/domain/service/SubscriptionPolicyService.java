package com.pausa.api.subscriptions.domain.service;

import com.pausa.api.subscriptions.domain.model.EstadoSuscripcion;
import com.pausa.api.subscriptions.domain.model.Plan;
import com.pausa.api.subscriptions.domain.model.Suscripcion;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;

/**
 * Servicio puro de dominio para evaluar vigencias, períodos de gracia, modo solo lectura
 * y precedencia de feature flags/límites (RN-SUS-01, RN-SUS-02, RN-SUS-03).
 * Sin dependencias ni anotaciones de Spring o JPA.
 */
public class SubscriptionPolicyService {

    private static final long SECONDS_PER_DAY = 86_400L;

    public record SubscriptionEvaluation(
            EstadoSuscripcion estadoEfectivo,
            long diasRestantes,
            long diasGraciaRestantes,
            boolean soloLectura,
            Map<String, Object> featuresEfectivas
    ) {
        public SubscriptionEvaluation {
            featuresEfectivas = featuresEfectivas == null
                    ? Collections.emptyMap()
                    : Collections.unmodifiableMap(new LinkedHashMap<>(featuresEfectivas));
        }
    }

    public EstadoSuscripcion evaluateEffectiveStatus(Suscripcion suscripcion, Instant now) {
        Objects.requireNonNull(suscripcion, "La suscripción es obligatoria");
        Objects.requireNonNull(suscripcion.estado(), "El estado de la suscripción es obligatorio");
        Objects.requireNonNull(suscripcion.fechaVencimiento(), "La fecha de vencimiento es obligatoria");
        Objects.requireNonNull(now, "La fecha actual (now) es obligatoria");

        if (suscripcion.estado() == EstadoSuscripcion.SUSPENDIDA) {
            return EstadoSuscripcion.SUSPENDIDA;
        }

        if (!now.isAfter(suscripcion.fechaVencimiento())) {
            return suscripcion.estado() == EstadoSuscripcion.TRIAL
                    ? EstadoSuscripcion.TRIAL
                    : EstadoSuscripcion.ACTIVA;
        }

        Instant graceLimit = suscripcion.fechaVencimiento().plus(suscripcion.diasGracia(), ChronoUnit.DAYS);
        if (!now.isAfter(graceLimit)) {
            return EstadoSuscripcion.GRACIA;
        }

        return EstadoSuscripcion.SUSPENDIDA;
    }

    public long calculateDaysRemaining(Suscripcion suscripcion, Instant now) {
        EstadoSuscripcion effectiveStatus = evaluateEffectiveStatus(suscripcion, now);
        if (effectiveStatus == EstadoSuscripcion.TRIAL || effectiveStatus == EstadoSuscripcion.ACTIVA) {
            return ceilDaysBetween(now, suscripcion.fechaVencimiento());
        }
        return 0L;
    }

    public long calculateGraceDaysRemaining(Suscripcion suscripcion, Instant now) {
        EstadoSuscripcion effectiveStatus = evaluateEffectiveStatus(suscripcion, now);
        if (effectiveStatus != EstadoSuscripcion.GRACIA) {
            return 0L;
        }
        Instant graceLimit = suscripcion.fechaVencimiento().plus(suscripcion.diasGracia(), ChronoUnit.DAYS);
        return ceilDaysBetween(now, graceLimit);
    }

    public boolean isReadOnly(Suscripcion suscripcion, Instant now) {
        return evaluateEffectiveStatus(suscripcion, now) == EstadoSuscripcion.SUSPENDIDA;
    }

    public boolean isFeatureEnabled(Suscripcion suscripcion, String featureKey) {
        Objects.requireNonNull(suscripcion, "La suscripción es obligatoria");
        return isFeatureEnabled(suscripcion, suscripcion.plan(), featureKey);
    }

    public boolean isFeatureEnabled(Suscripcion suscripcion, Plan plan, String featureKey) {
        if (featureKey == null || featureKey.isBlank()) {
            return false;
        }
        Object rawValue = resolveRawFeatureValue(suscripcion, plan, featureKey);
        if (rawValue instanceof Boolean booleanValue) {
            return booleanValue;
        }
        return false;
    }

    public OptionalInt resolveLimit(Suscripcion suscripcion, String limitKey) {
        Objects.requireNonNull(suscripcion, "La suscripción es obligatoria");
        return resolveLimit(suscripcion, suscripcion.plan(), limitKey);
    }

    public OptionalInt resolveLimit(Suscripcion suscripcion, Plan plan, String limitKey) {
        if (limitKey == null || limitKey.isBlank()) {
            return OptionalInt.empty();
        }
        Object rawValue = resolveRawFeatureValue(suscripcion, plan, limitKey);
        if (rawValue instanceof Number numberValue) {
            return OptionalInt.of(numberValue.intValue());
        }
        return OptionalInt.empty();
    }

    public Map<String, Object> resolveEffectiveFeatures(Suscripcion suscripcion, Plan plan) {
        Map<String, Object> resolved = new LinkedHashMap<>();
        if (plan != null && plan.features() != null) {
            resolved.putAll(plan.features());
        }
        if (suscripcion != null && suscripcion.overridesFeatures() != null) {
            for (Map.Entry<String, Object> entry : suscripcion.overridesFeatures().entrySet()) {
                if (entry.getValue() != null) {
                    resolved.put(entry.getKey(), entry.getValue());
                }
            }
        }
        return Collections.unmodifiableMap(resolved);
    }

    public SubscriptionEvaluation evaluate(Suscripcion suscripcion, Instant now) {
        Objects.requireNonNull(suscripcion, "La suscripción es obligatoria");
        return evaluate(suscripcion, suscripcion.plan(), now);
    }

    public SubscriptionEvaluation evaluate(Suscripcion suscripcion, Plan plan, Instant now) {
        EstadoSuscripcion effectiveStatus = evaluateEffectiveStatus(suscripcion, now);
        long diasRestantes = (effectiveStatus == EstadoSuscripcion.TRIAL || effectiveStatus == EstadoSuscripcion.ACTIVA)
                ? ceilDaysBetween(now, suscripcion.fechaVencimiento())
                : 0L;
        long diasGraciaRestantes = 0L;
        if (effectiveStatus == EstadoSuscripcion.GRACIA) {
            Instant graceLimit = suscripcion.fechaVencimiento().plus(suscripcion.diasGracia(), ChronoUnit.DAYS);
            diasGraciaRestantes = ceilDaysBetween(now, graceLimit);
        }
        boolean soloLectura = effectiveStatus == EstadoSuscripcion.SUSPENDIDA;
        Map<String, Object> featuresEfectivas = resolveEffectiveFeatures(suscripcion, plan);
        return new SubscriptionEvaluation(
                effectiveStatus,
                diasRestantes,
                diasGraciaRestantes,
                soloLectura,
                featuresEfectivas
        );
    }

    private Object resolveRawFeatureValue(Suscripcion suscripcion, Plan plan, String key) {
        if (suscripcion != null && suscripcion.overridesFeatures() != null) {
            Object override = suscripcion.overridesFeatures().get(key);
            if (override != null) {
                return override;
            }
        }
        if (plan != null && plan.features() != null) {
            return plan.features().get(key);
        }
        return null;
    }

    private long ceilDaysBetween(Instant start, Instant end) {
        Duration duration = Duration.between(start, end);
        if (duration.isZero() || duration.isNegative()) {
            return 0L;
        }
        long totalWholeSeconds = duration.getSeconds() + (duration.getNano() > 0 ? 1L : 0L);
        return (totalWholeSeconds + SECONDS_PER_DAY - 1L) / SECONDS_PER_DAY;
    }
}
