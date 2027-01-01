package com.pausa.api.subscriptions.infrastructure.adapter.in.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pausa.api.subscriptions.domain.model.EstadoSuscripcion;
import com.pausa.api.subscriptions.domain.model.Plan;
import com.pausa.api.subscriptions.domain.model.Suscripcion;
import com.pausa.api.subscriptions.domain.port.out.PlanRepositoryPort;
import com.pausa.api.subscriptions.domain.port.out.SubscriptionRepositoryPort;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests de integración sobre PostgreSQL real (esquema aislado 'pausa_subs_req_test')
 * cubriendo Flyway V1..V8, planes contratables, CRUD/validaciones de solicitudes comerciales,
 * exclusión de /api/v1/suscripcion/** del bloqueo 402 SUSPENDIDA, roles y aislamiento multi-tenant.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@ContextConfiguration(initializers = SubscriptionRequestsIntegrationTest.IsolatedSchemaInitializer.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class SubscriptionRequestsIntegrationTest {

    private static final String TEST_SCHEMA = "pausa_subs_req_test";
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

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private NamedParameterJdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private PlanRepositoryPort planRepositoryPort;
    @Autowired private SubscriptionRepositoryPort subscriptionRepositoryPort;

    private Long k1CompanyId;
    private Long k2CompanyId;
    private String k1AdminToken;
    private String k1CajeroToken;
    private String k2AdminToken;
    private Long k1FirstRequestId;

    @BeforeAll
    void setUp() throws Exception {
        String encodedPass = passwordEncoder.encode("test1234");
        jdbc.update(
                "UPDATE usuarios SET password_hash = :hash WHERE LOWER(username) = 'admin'",
                new MapSqlParameterSource("hash", encodedPass)
        );
        k1CompanyId = jdbc.queryForObject("SELECT id FROM companies ORDER BY id ASC LIMIT 1", Map.of(), Long.class);

        jdbc.update(
                "INSERT INTO usuarios (company_id, nombre, username, email, password_hash, rol, visible) "
                        + "VALUES (:companyId, 'Cajero K1', 'cajero_req', 'cajero_req@test.local', :hash, 'CAJERO', TRUE)",
                new MapSqlParameterSource().addValue("companyId", k1CompanyId).addValue("hash", encodedPass)
        );

        // Kiosco B en estado SUSPENDIDA para probar exclusión del 402 y aislamiento multi-tenant
        k2CompanyId = jdbc.queryForObject(
                "INSERT INTO companies (nombre, direccion, activo) VALUES ('Kiosco B Suspendido', 'Dir B', TRUE) RETURNING id",
                Map.of(),
                Long.class
        );
        jdbc.update(
                "INSERT INTO usuarios (company_id, nombre, username, email, password_hash, rol, visible) "
                        + "VALUES (:companyId, 'Admin K2', 'admin_k2_req', 'admin_k2@test.local', :hash, 'ADMIN', TRUE)",
                new MapSqlParameterSource().addValue("companyId", k2CompanyId).addValue("hash", encodedPass)
        );

        Plan basePlan = planRepositoryPort.findPlanByCodigo("BASE").orElseThrow();
        Instant now = Instant.now();
        subscriptionRepositoryPort.save(new Suscripcion(
                null,
                k2CompanyId,
                basePlan.id(),
                basePlan,
                EstadoSuscripcion.SUSPENDIDA,
                now.minus(40, ChronoUnit.DAYS),
                now.minus(10, ChronoUnit.DAYS),
                7,
                Map.of(),
                now
        ));

        k1AdminToken = loginAndGetToken("admin", "test1234");
        k1CajeroToken = loginAndGetToken("cajero_req", "test1234");
        k2AdminToken = loginAndGetToken("admin_k2_req", "test1234");
    }

    @AfterAll
    void tearDownSchema() {
        try (Connection conn = DriverManager.getConnection(DEV_BASE_URL, DB_USER, DB_PASS);
             Statement st = conn.createStatement()) {
            st.execute("DROP SCHEMA IF EXISTS " + TEST_SCHEMA + " CASCADE");
        } catch (Exception ignored) {
        }
    }

    @Test
    @Order(1)
    void listContractablePlans_excludesTrialAndReturnsActiveCommercialPlans() throws Exception {
        mockMvc.perform(get("/api/v1/suscripcion/planes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1AdminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[*].codigo", hasItem("BASE")))
                .andExpect(jsonPath("$[*].codigo", hasItem("PRO")))
                .andExpect(jsonPath("$[*].codigo", hasItem("ONLINE")))
                .andExpect(jsonPath("$[*].codigo", not(hasItem("TRIAL"))))
                .andExpect(jsonPath("$[0].precio_mensual").isNumber())
                .andExpect(jsonPath("$[0].features").isMap());
    }

    @Test
    @Order(2)
    void createAllFourRequestTypes_enforcesDuplicateConflictAndValidation400() throws Exception {
        // 1) COMPRA_CAMBIO_PLAN válida
        MvcResult r1 = mockMvc.perform(post("/api/v1/suscripcion/solicitudes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1AdminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tipo": "COMPRA_CAMBIO_PLAN",
                                  "plan_solicitado_codigo": "ONLINE",
                                  "motivo": "Queremos habilitar Tienda Online"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("COMPRA_CAMBIO_PLAN"))
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.plan_solicitado_codigo").value("ONLINE"))
                .andExpect(jsonPath("$.company_id").value(k1CompanyId.intValue()))
                .andReturn();
        k1FirstRequestId = readJson(r1).get("id").asLong();

        // Duplicada PENDIENTE del mismo tipo -> 409 REQUEST_ALREADY_PENDING
        mockMvc.perform(post("/api/v1/suscripcion/solicitudes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1AdminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tipo": "COMPRA_CAMBIO_PLAN",
                                  "plan_solicitado_codigo": "BASE"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REQUEST_ALREADY_PENDING"));

        // 2) RENOVACION válida con días por defecto (30)
        mockMvc.perform(post("/api/v1/suscripcion/solicitudes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1AdminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tipo": "RENOVACION",
                                  "referencia_pago": "MP-123456789",
                                  "motivo": "Transferencia mensual"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("RENOVACION"))
                .andExpect(jsonPath("$.dias_solicitados").value(30))
                .andExpect(jsonPath("$.referencia_pago").value("MP-123456789"));

        // 3) BAJA válida (no modifica la suscripción vigente)
        mockMvc.perform(post("/api/v1/suscripcion/solicitudes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1AdminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tipo": "BAJA",
                                  "motivo": "Cierre temporal por vacaciones"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("BAJA"))
                .andExpect(jsonPath("$.estado").value("PENDIENTE"));

        // Verificar que la suscripción de K1 sigue ACTIVA (BAJA no corta días pagos)
        mockMvc.perform(get("/api/v1/suscripcion/actual")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1AdminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ACTIVA"))
                .andExpect(jsonPath("$.solo_lectura").value(false));

        // 4) REEMBOLSO válido
        mockMvc.perform(post("/api/v1/suscripcion/solicitudes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1AdminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tipo": "REEMBOLSO",
                                  "referencia_pago": "MP-DUP-999",
                                  "motivo": "Cobro duplicado"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("REEMBOLSO"))
                .andExpect(jsonPath("$.estado").value("PENDIENTE"));

        // Listado ordenado DESC (REEMBOLSO más reciente primero)
        mockMvc.perform(get("/api/v1/suscripcion/solicitudes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1AdminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].tipo").value("REEMBOLSO"))
                .andExpect(jsonPath("$[3].tipo").value("COMPRA_CAMBIO_PLAN"));

        // Validaciones 400
        mockMvc.perform(post("/api/v1/suscripcion/solicitudes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1AdminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipo":"COMPRA_CAMBIO_PLAN","plan_solicitado_codigo":"TRIAL"}
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/suscripcion/solicitudes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1AdminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipo":"COMPRA_CAMBIO_PLAN","plan_solicitado_codigo":"INEXISTENTE"}
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/suscripcion/solicitudes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1AdminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipo":"RENOVACION","dias_solicitados":30}
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/suscripcion/solicitudes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1AdminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipo":"RENOVACION","referencia_pago":"MP-1","dias_solicitados":731}
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/suscripcion/solicitudes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1AdminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipo":"BAJA","motivo":"   "}
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/suscripcion/solicitudes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1AdminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipo":"REEMBOLSO","motivo":"Sin referencia"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    @Order(3)
    void suspendedKiosk_canCreateAndCancelSubscriptionRequestsWithout402() throws Exception {
        // K2 (SUSPENDIDA) sigue recibiendo 402 en ventas
        mockMvc.perform(post("/api/v1/ventas")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2AdminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.code").value("SUBSCRIPTION_SUSPENDED"));

        // Pero PUEDE solicitar renovación sin recibir 402
        MvcResult createdRes = mockMvc.perform(post("/api/v1/suscripcion/solicitudes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2AdminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tipo": "RENOVACION",
                                  "dias_solicitados": 60,
                                  "referencia_pago": "TRANSF-K2-001",
                                  "motivo": "Regularización de cuenta suspendida"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.company_id").value(k2CompanyId.intValue()))
                .andExpect(jsonPath("$.dias_solicitados").value(60))
                .andReturn();
        long k2RequestId = readJson(createdRes).get("id").asLong();

        // También puede cancelar su solicitud PENDIENTE sin recibir 402
        mockMvc.perform(patch("/api/v1/suscripcion/solicitudes/" + k2RequestId + "/cancelar")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2AdminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("CANCELADA"));

        // Intentar cancelar nuevamente -> 409 Conflict
        mockMvc.perform(patch("/api/v1/suscripcion/solicitudes/" + k2RequestId + "/cancelar")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2AdminToken)))
                .andExpect(status().isConflict());
    }

    @Test
    @Order(4)
    void roleAndMultiTenantIsolation_cajeroGets403AndK2CannotAccessK1Requests() throws Exception {
        // CAJERO recibe 403 en POST y PATCH
        mockMvc.perform(post("/api/v1/suscripcion/solicitudes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1CajeroToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipo":"BAJA","motivo":"Intento cajero"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/v1/suscripcion/solicitudes/" + k1FirstRequestId + "/cancelar")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1CajeroToken)))
                .andExpect(status().isForbidden());

        // K2 (ADMIN) solo ve sus propias solicitudes (1 cancelada), no las 4 de K1
        MvcResult k2ListRes = mockMvc.perform(get("/api/v1/suscripcion/solicitudes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2AdminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andReturn();
        assertThat(readJson(k2ListRes).get(0).get("company_id").asLong()).isEqualTo(k2CompanyId);

        // K2 (ADMIN) no puede cancelar una solicitud de K1 -> 404
        mockMvc.perform(patch("/api/v1/suscripcion/solicitudes/" + k1FirstRequestId + "/cancelar")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2AdminToken)))
                .andExpect(status().isNotFound());
    }

    private String loginAndGetToken(String username, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"%s"}
                                """.formatted(username, password)))
                .andExpect(status().isOk())
                .andReturn();
        return readJson(res).get("token").asText();
    }

    private JsonNode readJson(MvcResult res) throws Exception {
        return objectMapper.readTree(res.getResponse().getContentAsString());
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private static String envOrDefault(String key, String fallback) {
        String val = System.getenv(key);
        return (val != null && !val.isBlank()) ? val : fallback;
    }
}
