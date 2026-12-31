package com.pausa.api.subscriptions.domain.service;

import com.pausa.api.subscriptions.domain.model.EstadoSuscripcion;
import com.pausa.api.subscriptions.domain.model.Plan;
import com.pausa.api.subscriptions.domain.model.Suscripcion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SubscriptionPolicyServiceTest {

    private static final Instant BASE_TIME = Instant.parse("2026-12-01T00:00:00Z");
    private static final Instant EXPIRATION = Instant.parse("2026-12-31T23:59:59Z");

    private SubscriptionPolicyService policyService;
    private Plan planBase;
    private Plan planPro;

    @BeforeEach
    void setUp() {
        policyService = new SubscriptionPolicyService();

        planBase = new Plan(
                2L,
                "BASE",
                "PAUSA Base",
                "Plan mostrador",
                BigDecimal.ZERO,
                Map.of(
                        "catalogo_maestro", false,
                        "reportes_bi", false,
                        "caja_fuerte_sheets", false,
                        "ticket_termico", true,
                        "tienda_online", false,
                        "max_empleados", 3,
                        "max_sucursales", 1
                ),
                true,
                BASE_TIME,
                BASE_TIME
        );

        planPro = new Plan(
                3L,
                "PRO",
                "PAUSA Pro",
                "Plan gestion + BI",
                BigDecimal.ZERO,
                Map.of(
                        "catalogo_maestro", true,
                        "reportes_bi", true,
                        "caja_fuerte_sheets", true,
                        "ticket_termico", true,
                        "tienda_online", false,
                        "max_empleados", 10,
                        "max_sucursales", 3
                ),
                true,
                BASE_TIME,
                BASE_TIME
        );
    }

    @Test
    void featurePrecedence_positiveOverrideWinsOverPlanFalse() {
        Suscripcion sub = buildSuscripcion(
                planBase,
                EstadoSuscripcion.ACTIVA,
                EXPIRATION,
                7,
                Map.of("catalogo_maestro", true, "reportes_bi", true)
        );

        assertThat(policyService.isFeatureEnabled(sub, "catalogo_maestro")).isTrue();
        assertThat(policyService.isFeatureEnabled(sub, "reportes_bi")).isTrue();
        assertThat(policyService.isFeatureEnabled(sub, "caja_fuerte_sheets")).isFalse();
        assertThat(policyService.isFeatureEnabled(sub, "ticket_termico")).isTrue();
    }

    @Test
    void featurePrecedence_negativeOverrideWinsOverPlanTrue() {
        Suscripcion sub = buildSuscripcion(
                planPro,
                EstadoSuscripcion.ACTIVA,
                EXPIRATION,
                7,
                Map.of("catalogo_maestro", false)
        );

        assertThat(policyService.isFeatureEnabled(sub, "catalogo_maestro")).isFalse();
        assertThat(policyService.isFeatureEnabled(sub, "reportes_bi")).isTrue();
    }

    @Test
    void featurePrecedence_nullOverrideFallsBackToPlanAndMissingReturnsFalse() {
        Map<String, Object> overrides = new HashMap<>();
        overrides.put("catalogo_maestro", null);
        overrides.put("flag_no_booleano", "si");
        overrides.put("limit_override", 5);

        Suscripcion sub = buildSuscripcion(planPro, EstadoSuscripcion.ACTIVA, EXPIRATION, 7, overrides);

        assertThat(policyService.isFeatureEnabled(sub, "catalogo_maestro")).isTrue();
        assertThat(policyService.isFeatureEnabled(sub, "feature_inexistente")).isFalse();
        assertThat(policyService.isFeatureEnabled(sub, "flag_no_booleano")).isFalse();
        assertThat(policyService.isFeatureEnabled(sub, "limit_override")).isFalse();
        assertThat(policyService.isFeatureEnabled(sub, "   ")).isFalse();
        assertThat(policyService.isFeatureEnabled(sub, null)).isFalse();
    }

    @Test
    void limitsAndEffectiveFeatures_respectOverridePrecedence() {
        Map<String, Object> overrides = new LinkedHashMap<>();
        overrides.put("catalogo_maestro", true);
        overrides.put("max_empleados", 7L);
        overrides.put("null_override", null);

        Suscripcion sub = buildSuscripcion(planBase, EstadoSuscripcion.ACTIVA, EXPIRATION, 7, overrides);

        assertThat(policyService.resolveLimit(sub, "max_empleados")).hasValue(7);
        assertThat(policyService.resolveLimit(sub, "max_sucursales")).hasValue(1);
        assertThat(policyService.resolveLimit(sub, "inexistente")).isEmpty();
        assertThat(policyService.resolveLimit(sub, "ticket_termico")).isEmpty();

        Map<String, Object> effective = policyService.resolveEffectiveFeatures(sub, planBase);
        assertThat(effective)
                .containsEntry("catalogo_maestro", true)
                .containsEntry("reportes_bi", false)
                .containsEntry("max_empleados", 7L)
                .containsEntry("max_sucursales", 1)
                .doesNotContainKey("null_override");
    }

    @Test
    void statusEvaluation_activeAndTrialBeforeExpiration() {
        Instant now = EXPIRATION.minus(5, ChronoUnit.DAYS);

        Suscripcion active = buildSuscripcion(planPro, EstadoSuscripcion.ACTIVA, EXPIRATION, 7, Map.of());
        SubscriptionPolicyService.SubscriptionEvaluation activeEval = policyService.evaluate(active, now);
        assertThat(activeEval.estadoEfectivo()).isEqualTo(EstadoSuscripcion.ACTIVA);
        assertThat(activeEval.diasRestantes()).isEqualTo(5L);
        assertThat(activeEval.diasGraciaRestantes()).isEqualTo(0L);
        assertThat(activeEval.soloLectura()).isFalse();

        Suscripcion trial = buildSuscripcion(planPro, EstadoSuscripcion.TRIAL, EXPIRATION, 7, Map.of());
        SubscriptionPolicyService.SubscriptionEvaluation trialEval = policyService.evaluate(trial, now);
        assertThat(trialEval.estadoEfectivo()).isEqualTo(EstadoSuscripcion.TRIAL);
        assertThat(trialEval.diasRestantes()).isEqualTo(5L);
        assertThat(trialEval.diasGraciaRestantes()).isEqualTo(0L);
        assertThat(trialEval.soloLectura()).isFalse();
    }

    @Test
    void statusEvaluation_exactExpirationBoundaryRemainsActiveOrTrialWithZeroDaysLeft() {
        Suscripcion active = buildSuscripcion(planPro, EstadoSuscripcion.ACTIVA, EXPIRATION, 7, Map.of());
        assertThat(policyService.evaluateEffectiveStatus(active, EXPIRATION)).isEqualTo(EstadoSuscripcion.ACTIVA);
        assertThat(policyService.calculateDaysRemaining(active, EXPIRATION)).isEqualTo(0L);
        assertThat(policyService.calculateGraceDaysRemaining(active, EXPIRATION)).isEqualTo(0L);
        assertThat(policyService.isReadOnly(active, EXPIRATION)).isFalse();

        Suscripcion trial = buildSuscripcion(planPro, EstadoSuscripcion.TRIAL, EXPIRATION, 7, Map.of());
        assertThat(policyService.evaluateEffectiveStatus(trial, EXPIRATION)).isEqualTo(EstadoSuscripcion.TRIAL);
        assertThat(policyService.calculateDaysRemaining(trial, EXPIRATION)).isEqualTo(0L);
        assertThat(policyService.isReadOnly(trial, EXPIRATION)).isFalse();
    }

    @Test
    void statusEvaluation_gracePeriodDay0Day3AndExactEndBoundary() {
        Suscripcion sub = buildSuscripcion(planPro, EstadoSuscripcion.ACTIVA, EXPIRATION, 7, Map.of());

        // Día 0 de gracia: venció hace 1 segundo -> GRACIA, 7 días restantes
        Instant graceDay0 = EXPIRATION.plusSeconds(1);
        assertThat(policyService.evaluateEffectiveStatus(sub, graceDay0)).isEqualTo(EstadoSuscripcion.GRACIA);
        assertThat(policyService.calculateDaysRemaining(sub, graceDay0)).isEqualTo(0L);
        assertThat(policyService.calculateGraceDaysRemaining(sub, graceDay0)).isEqualTo(7L);
        assertThat(policyService.isReadOnly(sub, graceDay0)).isFalse();

        // Vencida hace 3 días exactos -> GRACIA, 4 días restantes
        Instant graceDay3 = EXPIRATION.plus(3, ChronoUnit.DAYS);
        assertThat(policyService.evaluateEffectiveStatus(sub, graceDay3)).isEqualTo(EstadoSuscripcion.GRACIA);
        assertThat(policyService.calculateGraceDaysRemaining(sub, graceDay3)).isEqualTo(4L);
        assertThat(policyService.isReadOnly(sub, graceDay3)).isFalse();

        // Borde exacto fin de gracia (día 7) -> GRACIA, 0 días de gracia restantes
        Instant graceEndExact = EXPIRATION.plus(7, ChronoUnit.DAYS);
        assertThat(policyService.evaluateEffectiveStatus(sub, graceEndExact)).isEqualTo(EstadoSuscripcion.GRACIA);
        assertThat(policyService.calculateGraceDaysRemaining(sub, graceEndExact)).isEqualTo(0L);
        assertThat(policyService.isReadOnly(sub, graceEndExact)).isFalse();
    }

    @Test
    void statusEvaluation_afterGraceLimitAndDay8TransitionsToSuspendedReadOnly() {
        Suscripcion sub = buildSuscripcion(planPro, EstadoSuscripcion.ACTIVA, EXPIRATION, 7, Map.of());

        // 1 segundo después del límite de gracia -> SUSPENDIDA
        Instant justAfterGrace = EXPIRATION.plus(7, ChronoUnit.DAYS).plusSeconds(1);
        assertThat(policyService.evaluateEffectiveStatus(sub, justAfterGrace)).isEqualTo(EstadoSuscripcion.SUSPENDIDA);
        assertThat(policyService.calculateGraceDaysRemaining(sub, justAfterGrace)).isEqualTo(0L);
        assertThat(policyService.isReadOnly(sub, justAfterGrace)).isTrue();

        // Día 8 post vencimiento -> SUSPENDIDA
        Instant day8 = EXPIRATION.plus(8, ChronoUnit.DAYS);
        SubscriptionPolicyService.SubscriptionEvaluation eval = policyService.evaluate(sub, day8);
        assertThat(eval.estadoEfectivo()).isEqualTo(EstadoSuscripcion.SUSPENDIDA);
        assertThat(eval.diasRestantes()).isEqualTo(0L);
        assertThat(eval.diasGraciaRestantes()).isEqualTo(0L);
        assertThat(eval.soloLectura()).isTrue();
    }

    @Test
    void statusEvaluation_zeroGraceDaysSuspendsImmediatelyAfterExpiration() {
        Suscripcion sub = buildSuscripcion(planPro, EstadoSuscripcion.ACTIVA, EXPIRATION, 0, Map.of());

        assertThat(policyService.evaluateEffectiveStatus(sub, EXPIRATION)).isEqualTo(EstadoSuscripcion.ACTIVA);
        assertThat(policyService.evaluateEffectiveStatus(sub, EXPIRATION.plusSeconds(1)))
                .isEqualTo(EstadoSuscripcion.SUSPENDIDA);
        assertThat(policyService.isReadOnly(sub, EXPIRATION.plusSeconds(1))).isTrue();
    }

    @Test
    void statusEvaluation_trialAlsoTransitionsToGraceAndSuspended() {
        Suscripcion trial = buildSuscripcion(planPro, EstadoSuscripcion.TRIAL, EXPIRATION, 7, Map.of());

        assertThat(policyService.evaluateEffectiveStatus(trial, EXPIRATION.plus(2, ChronoUnit.DAYS)))
                .isEqualTo(EstadoSuscripcion.GRACIA);
        assertThat(policyService.evaluateEffectiveStatus(trial, EXPIRATION.plus(8, ChronoUnit.DAYS)))
                .isEqualTo(EstadoSuscripcion.SUSPENDIDA);
    }

    @Test
    void statusEvaluation_manualSuspensionOverridesFutureExpirationAndGracePeriod() {
        Suscripcion suspended = buildSuscripcion(planPro, EstadoSuscripcion.SUSPENDIDA, EXPIRATION, 7, Map.of());

        Instant futureNow = EXPIRATION.minus(30, ChronoUnit.DAYS);
        SubscriptionPolicyService.SubscriptionEvaluation futureEval = policyService.evaluate(suspended, futureNow);
        assertThat(futureEval.estadoEfectivo()).isEqualTo(EstadoSuscripcion.SUSPENDIDA);
        assertThat(futureEval.diasRestantes()).isEqualTo(0L);
        assertThat(futureEval.diasGraciaRestantes()).isEqualTo(0L);
        assertThat(futureEval.soloLectura()).isTrue();

        Instant graceNow = EXPIRATION.plus(2, ChronoUnit.DAYS);
        assertThat(policyService.evaluateEffectiveStatus(suspended, graceNow)).isEqualTo(EstadoSuscripcion.SUSPENDIDA);
        assertThat(policyService.isReadOnly(suspended, graceNow)).isTrue();
    }

    @Test
    void domainModel_rejectsNegativeGraceDaysAndHandlesPartialDayRoundingUp() {
        assertThatThrownBy(() -> buildSuscripcion(planPro, EstadoSuscripcion.ACTIVA, EXPIRATION, -1, Map.of()))
                .isInstanceOf(IllegalArgumentException.class);

        Suscripcion sub = buildSuscripcion(planPro, EstadoSuscripcion.ACTIVA, EXPIRATION, 7, Map.of());
        // 1 segundo antes del vencimiento -> 1 día restante (ceil)
        assertThat(policyService.calculateDaysRemaining(sub, EXPIRATION.minusSeconds(1))).isEqualTo(1L);
        // 1 día + 1 segundo antes del vencimiento -> 2 días restantes (ceil)
        assertThat(policyService.calculateDaysRemaining(sub, EXPIRATION.minus(1, ChronoUnit.DAYS).minusSeconds(1)))
                .isEqualTo(2L);
    }

    private Suscripcion buildSuscripcion(
            Plan plan,
            EstadoSuscripcion estado,
            Instant fechaVencimiento,
            int diasGracia,
            Map<String, Object> overrides
    ) {
        return new Suscripcion(
                1L,
                1L,
                plan.id(),
                plan,
                estado,
                BASE_TIME,
                fechaVencimiento,
                diasGracia,
                overrides,
                BASE_TIME
        );
    }
}
