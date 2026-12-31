package com.pausa.api.subscriptions.infrastructure.adapter.out.persistence;

import com.pausa.api.subscriptions.domain.model.EstadoSuscripcion;
import com.pausa.api.subscriptions.domain.model.Plan;
import com.pausa.api.subscriptions.domain.model.Suscripcion;
import com.pausa.api.subscriptions.domain.model.SuscripcionHistorial;
import com.pausa.api.subscriptions.domain.port.out.PlanRepositoryPort;
import com.pausa.api.subscriptions.domain.port.out.SubscriptionRepositoryPort;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifica que Flyway V1..V6 aplica limpiamente en PostgreSQL real con ddl-auto=validate,
 * que los 4 planes base se siembran con la matriz exacta, que company_id=1 recibe
 * suscripción PRO ACTIVA (~365 días) y que SubscriptionPersistenceAdapter persiste JSONB e historial.
 */
@SpringBootTest
@ActiveProfiles("test")
@ContextConfiguration(initializers = SubscriptionPersistenceIntegrationTest.IsolatedSchemaInitializer.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SubscriptionPersistenceIntegrationTest {

    private static final String TEST_SCHEMA = "pausa_subs_test";
    private static final String DEV_BASE_URL = envOrDefault(
            "SPRING_DATASOURCE_URL", "jdbc:postgresql://localhost:5433/pausa_db");
    private static final String DB_USER = envOrDefault("SPRING_DATASOURCE_USERNAME", "pausa_user");
    private static final String DB_PASS = envOrDefault("SPRING_DATASOURCE_PASSWORD", "pausa_pass");

    static class IsolatedSchemaInitializer implements ApplicationContextInitializer<ConfigurableApplicationContext> {
        @Override
        public void initialize(ConfigurableApplicationContext context) {
            try (Connection conn = DriverManager.getConnection(DEV_BASE_URL, DB_USER, DB_PASS);
                 Statement st = conn.createStatement()) {
                st.execute("DROP SCHEMA IF EXISTS " + TEST_SCHEMA + " CASCADE");
                st.execute("CREATE SCHEMA " + TEST_SCHEMA);
            } catch (Exception ex) {
                throw new IllegalStateException("No se pudo crear el esquema aislado " + TEST_SCHEMA, ex);
            }

            String sep = DEV_BASE_URL.contains("?") ? "&" : "?";
            String schemaUrl = DEV_BASE_URL + sep + "currentSchema=" + TEST_SCHEMA;

            TestPropertyValues.of(
                    "spring.datasource.url=" + schemaUrl,
                    "spring.datasource.username=" + DB_USER,
                    "spring.datasource.password=" + DB_PASS,
                    "spring.flyway.schemas=" + TEST_SCHEMA,
                    "spring.flyway.default-schema=" + TEST_SCHEMA,
                    "spring.jpa.properties.hibernate.default_schema=" + TEST_SCHEMA,
                    "pausa.safebox.scheduler.enabled=false"
            ).applyTo(context.getEnvironment());
        }
    }

    @Autowired
    private PlanRepositoryPort planRepositoryPort;

    @Autowired
    private SubscriptionRepositoryPort subscriptionRepositoryPort;

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    @AfterAll
    void tearDownSchema() {
        try (Connection conn = DriverManager.getConnection(DEV_BASE_URL, DB_USER, DB_PASS);
             Statement st = conn.createStatement()) {
            st.execute("DROP SCHEMA IF EXISTS " + TEST_SCHEMA + " CASCADE");
        } catch (Exception ignored) {
        }
    }

    @Test
    void v6SeedsFourPlansWithExactFeatureMatrix() {
        List<Plan> plans = planRepositoryPort.findAllActivePlans();
        assertThat(plans).hasSize(4);
        assertThat(plans).extracting(Plan::codigo).containsExactlyInAnyOrder("TRIAL", "BASE", "PRO", "ONLINE");

        Plan trial = planRepositoryPort.findPlanByCodigo("TRIAL").orElseThrow();
        assertThat(trial.features())
                .containsEntry("catalogo_maestro", true)
                .containsEntry("reportes_bi", true)
                .containsEntry("caja_fuerte_sheets", true)
                .containsEntry("ticket_termico", true)
                .containsEntry("tienda_online", false)
                .containsEntry("max_empleados", 5)
                .containsEntry("max_sucursales", 1);

        Plan base = planRepositoryPort.findPlanByCodigo("BASE").orElseThrow();
        assertThat(base.features())
                .containsEntry("catalogo_maestro", false)
                .containsEntry("reportes_bi", false)
                .containsEntry("caja_fuerte_sheets", false)
                .containsEntry("ticket_termico", true)
                .containsEntry("tienda_online", false)
                .containsEntry("max_empleados", 3)
                .containsEntry("max_sucursales", 1);

        Plan pro = planRepositoryPort.findPlanByCodigo("PRO").orElseThrow();
        assertThat(pro.features())
                .containsEntry("catalogo_maestro", true)
                .containsEntry("reportes_bi", true)
                .containsEntry("caja_fuerte_sheets", true)
                .containsEntry("ticket_termico", true)
                .containsEntry("tienda_online", false)
                .containsEntry("max_empleados", 10)
                .containsEntry("max_sucursales", 3);

        Plan online = planRepositoryPort.findPlanByCodigo("ONLINE").orElseThrow();
        assertThat(online.features())
                .containsEntry("catalogo_maestro", true)
                .containsEntry("reportes_bi", true)
                .containsEntry("caja_fuerte_sheets", true)
                .containsEntry("ticket_termico", true)
                .containsEntry("tienda_online", true)
                .containsEntry("max_empleados", 20)
                .containsEntry("max_sucursales", 5);
    }

    @Test
    void v6AssignsActiveProSubscriptionForExistingCompanyAndPersistsOverridesAndHistory() {
        Long companyId = jdbc.queryForObject(
                "SELECT id FROM companies ORDER BY id ASC LIMIT 1",
                Map.of(),
                Long.class
        );
        Long adminUserId = jdbc.queryForObject(
                "SELECT id FROM usuarios ORDER BY id ASC LIMIT 1",
                Map.of(),
                Long.class
        );

        Suscripcion initial = subscriptionRepositoryPort.findByCompanyId(companyId).orElseThrow();
        assertThat(initial.plan().codigo()).isEqualTo("PRO");
        assertThat(initial.estado()).isEqualTo(EstadoSuscripcion.ACTIVA);
        assertThat(initial.diasGracia()).isEqualTo(7);
        assertThat(initial.overridesFeatures()).isEmpty();

        long daysValid = Duration.between(initial.fechaInicio(), initial.fechaVencimiento()).toDays();
        assertThat(daysValid).isBetween(364L, 366L);

        // Cambiar a BASE con override JSONB positivo
        Plan base = planRepositoryPort.findPlanByCodigo("BASE").orElseThrow();
        Suscripcion updated = subscriptionRepositoryPort.save(new Suscripcion(
                initial.id(),
                initial.companyId(),
                base.id(),
                base,
                EstadoSuscripcion.ACTIVA,
                initial.fechaInicio(),
                initial.fechaVencimiento(),
                7,
                Map.of("catalogo_maestro", true, "max_empleados", 6),
                Instant.now()
        ));

        Suscripcion reloaded = subscriptionRepositoryPort.findByCompanyId(companyId).orElseThrow();
        assertThat(reloaded.id()).isEqualTo(updated.id());
        assertThat(reloaded.plan().codigo()).isEqualTo("BASE");
        assertThat(reloaded.overridesFeatures())
                .containsEntry("catalogo_maestro", true)
                .containsEntry("max_empleados", 6);

        // Guardar dos eventos de historial y verificar orden descendente por created_at
        Instant t1 = Instant.now().minus(1, ChronoUnit.HOURS);
        Instant t2 = Instant.now();

        subscriptionRepositoryPort.saveHistorial(new SuscripcionHistorial(
                null,
                reloaded.id(),
                companyId,
                SuscripcionHistorial.EVENTO_CAMBIO_PLAN,
                "PRO",
                "BASE",
                null,
                null,
                "Downgrade inicial de prueba",
                adminUserId,
                t1
        ));

        subscriptionRepositoryPort.saveHistorial(new SuscripcionHistorial(
                null,
                reloaded.id(),
                companyId,
                SuscripcionHistorial.EVENTO_OVERRIDE_FEATURE,
                "BASE",
                "BASE",
                null,
                null,
                "Add-on catalogo_maestro habilitado",
                adminUserId,
                t2
        ));

        List<SuscripcionHistorial> historial = subscriptionRepositoryPort.findHistorialByCompanyId(companyId);
        assertThat(historial).hasSize(2);
        assertThat(historial.get(0).tipoEvento()).isEqualTo(SuscripcionHistorial.EVENTO_OVERRIDE_FEATURE);
        assertThat(historial.get(1).tipoEvento()).isEqualTo(SuscripcionHistorial.EVENTO_CAMBIO_PLAN);
        assertThat(historial.get(1).planAnteriorCodigo()).isEqualTo("PRO");
        assertThat(historial.get(1).planNuevoCodigo()).isEqualTo("BASE");
    }

    private static String envOrDefault(String key, String fallback) {
        String val = System.getenv(key);
        return (val != null && !val.isBlank()) ? val : fallback;
    }
}
