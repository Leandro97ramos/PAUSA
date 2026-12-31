package com.pausa.api.subscriptions.infrastructure.adapter.in.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pausa.api.shared.infrastructure.security.AuthenticatedUser;
import com.pausa.api.shared.infrastructure.security.JwtService;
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
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests de integración de US-SUS-02 sobre PostgreSQL real (esquema aislado 'pausa_subs_guard_test'):
 * - GET /api/v1/suscripcion/actual aislado por company_id del JWT
 * - @RequiresFeature en Reportes BI y Caja Fuerte Sheets (403 FEATURE_NOT_IN_PLAN vs 200 con override)
 * - Estado GRACIA calculado al vuelo con headers X-Subscription-Status y X-Subscription-Grace-Days-Left
 * - Estado SUSPENDIDA calculado al vuelo (402 en escritura, 200 en lectura y exclusiones)
 * - Límite RN-SUS-05 max_empleados (403 PLAN_LIMIT_REACHED)
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@ContextConfiguration(initializers = SubscriptionGuardIntegrationTest.IsolatedSchemaInitializer.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class SubscriptionGuardIntegrationTest {

    private static final String TEST_SCHEMA = "pausa_subs_guard_test";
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
    @Autowired private JwtService jwtService;
    @Autowired private PlanRepositoryPort planRepositoryPort;
    @Autowired private SubscriptionRepositoryPort subscriptionRepositoryPort;

    private Long k1CompanyId;
    private Long k2CompanyId;
    private String k1Token;
    private String k2Token;
    private Long estadoCreditoActivoId;

    @BeforeAll
    void setUp() throws Exception {
        String encodedPass = passwordEncoder.encode("test1234");
        jdbc.update(
                "UPDATE usuarios SET password_hash = :hash WHERE LOWER(username) = 'admin'",
                new MapSqlParameterSource("hash", encodedPass)
        );
        k1CompanyId = jdbc.queryForObject("SELECT id FROM companies ORDER BY id ASC LIMIT 1", Map.of(), Long.class);

        k2CompanyId = jdbc.queryForObject(
                "INSERT INTO companies (nombre, direccion, activo) VALUES ('Kiosco Base Test', 'Dir 2', TRUE) RETURNING id",
                Map.of(),
                Long.class
        );
        jdbc.update(
                "INSERT INTO usuarios (company_id, nombre, username, email, password_hash, rol, visible) "
                        + "VALUES (:companyId, 'Admin Base', 'admin_base', 'base@test.local', :hash, 'ADMIN', TRUE)",
                new MapSqlParameterSource()
                        .addValue("companyId", k2CompanyId)
                        .addValue("hash", encodedPass)
        );

        Plan basePlan = planRepositoryPort.findPlanByCodigo("BASE").orElseThrow();
        Instant now = Instant.now();
        subscriptionRepositoryPort.save(new Suscripcion(
                null,
                k2CompanyId,
                basePlan.id(),
                basePlan,
                EstadoSuscripcion.ACTIVA,
                now.minus(5, ChronoUnit.DAYS),
                now.plus(25, ChronoUnit.DAYS),
                7,
                Map.of(),
                now
        ));

        estadoCreditoActivoId = jdbc.queryForObject("""
                SELECT cd.id
                FROM configuracion_detalle cd
                JOIN configuracion_cabecera cc ON cc.id = cd.config_header_id
                WHERE cc.code = 'ESTADO_CREDITO'
                  AND cd.code = 'ACTIVO'
                  AND cd.company_id IS NULL
                """, Map.of(), Long.class);

        k1Token = loginAndGetToken("admin", "test1234");
        k2Token = loginAndGetToken("admin_base", "test1234");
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
    void getCurrentSubscription_derivesCompanyIdStrictlyFromJwt() throws Exception {
        // Kiosco 1 (PRO) intentando pasar company_id de Kiosco 2 como query param -> ignora el param
        mockMvc.perform(get("/api/v1/suscripcion/actual")
                        .param("company_id", String.valueOf(k2CompanyId))
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.company_id").value(k1CompanyId.intValue()))
                .andExpect(jsonPath("$.plan.codigo").value("PRO"))
                .andExpect(jsonPath("$.plan.nombre").value("PAUSA Pro"))
                .andExpect(jsonPath("$.estado").value("ACTIVA"))
                .andExpect(jsonPath("$.fecha_inicio").isNotEmpty())
                .andExpect(jsonPath("$.fecha_vencimiento").isNotEmpty())
                .andExpect(jsonPath("$.dias_restantes").isNumber())
                .andExpect(jsonPath("$.dias_gracia_restantes").value(0))
                .andExpect(jsonPath("$.solo_lectura").value(false))
                .andExpect(jsonPath("$.features.reportes_bi").value(true))
                .andExpect(jsonPath("$.features.caja_fuerte_sheets").value(true))
                .andExpect(jsonPath("$.features.tienda_online").value(false))
                .andExpect(jsonPath("$.features.max_empleados").value(10));

        // Kiosco 2 (BASE)
        mockMvc.perform(get("/api/v1/suscripcion/actual")
                        .param("company_id", String.valueOf(k1CompanyId))
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.company_id").value(k2CompanyId.intValue()))
                .andExpect(jsonPath("$.plan.codigo").value("BASE"))
                .andExpect(jsonPath("$.features.reportes_bi").value(false))
                .andExpect(jsonPath("$.features.caja_fuerte_sheets").value(false))
                .andExpect(jsonPath("$.features.max_empleados").value(3));
    }

    @Test
    @Order(2)
    void featureGuard_basePlanGets403AndOverrideGrants200() throws Exception {
        // Sin overrides: BASE recibe 403 FEATURE_NOT_IN_PLAN en Reportes BI y Caja Fuerte Sheets
        mockMvc.perform(get("/api/v1/reportes/resumen")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FEATURE_NOT_IN_PLAN"))
                .andExpect(jsonPath("$.feature").value("reportes_bi"))
                .andExpect(jsonPath("$.plan_actual").value("BASE"))
                .andExpect(jsonPath("$.plan_requerido").value("PRO"));

        mockMvc.perform(post("/api/v1/tesoreria/caja-fuerte/sincronizar")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FEATURE_NOT_IN_PLAN"))
                .andExpect(jsonPath("$.feature").value("caja_fuerte_sheets"))
                .andExpect(jsonPath("$.plan_actual").value("BASE"))
                .andExpect(jsonPath("$.plan_requerido").value("PRO"));

        // Activar overrides para K2 -> ambos endpoints responden 200 OK
        Suscripcion sub = subscriptionRepositoryPort.findByCompanyId(k2CompanyId).orElseThrow();
        subscriptionRepositoryPort.save(new Suscripcion(
                sub.id(),
                sub.companyId(),
                sub.planId(),
                sub.plan(),
                sub.estado(),
                sub.fechaInicio(),
                sub.fechaVencimiento(),
                sub.diasGracia(),
                Map.of("reportes_bi", true, "caja_fuerte_sheets", true),
                Instant.now()
        ));

        mockMvc.perform(get("/api/v1/reportes/resumen")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/tesoreria/caja-fuerte/sincronizar")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isOk());

        // Limpiar overrides para las siguientes pruebas
        Suscripcion reloaded = subscriptionRepositoryPort.findByCompanyId(k2CompanyId).orElseThrow();
        subscriptionRepositoryPort.save(new Suscripcion(
                reloaded.id(),
                reloaded.companyId(),
                reloaded.planId(),
                reloaded.plan(),
                reloaded.estado(),
                reloaded.fechaInicio(),
                reloaded.fechaVencimiento(),
                reloaded.diasGracia(),
                Map.of(),
                Instant.now()
        ));
    }

    @Test
    @Order(3)
    void employeeLimit_maxEmpleadosEnforcedOnBasePlanAndFreesSlotAfterDeactivate() throws Exception {
        // K2 (BASE) permite hasta 3 empleados activos
        Long emp1 = createEmployeeAndReturnId(k2Token, "Empleado Uno");
        createEmployeeAndReturnId(k2Token, "Empleado Dos");
        createEmployeeAndReturnId(k2Token, "Empleado Tres");

        // 4to empleado -> 403 PLAN_LIMIT_REACHED
        mockMvc.perform(post("/api/v1/empleados")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Empleado Cuatro","rol_operativo":"CAJERO"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PLAN_LIMIT_REACHED"))
                .andExpect(jsonPath("$.limit_key").value("max_empleados"))
                .andExpect(jsonPath("$.current_value").value(3))
                .andExpect(jsonPath("$.max_value").value(3));

        // Baja lógica libera 1 cupo -> ahora sí permite crear
        mockMvc.perform(patch("/api/v1/empleados/" + emp1 + "/deactivate")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isOk());

        createEmployeeAndReturnId(k2Token, "Empleado Cuatro");
    }

    @Test
    @Order(4)
    void gracePeriod_computedOnTheFlyAllowsOperationsAndSetsGraceHeaders() throws Exception {
        // Estado persistido en ACTIVA pero venció hace 3 días (dias_gracia = 7 -> 4 días restantes)
        Instant expiredThreeDaysAgo = Instant.now().minus(3, ChronoUnit.DAYS).minusSeconds(30);
        jdbc.update(
                "UPDATE suscripciones SET estado = 'ACTIVA', fecha_vencimiento = :fv, dias_gracia = 7 WHERE company_id = :cId",
                new MapSqlParameterSource()
                        .addValue("fv", Timestamp.from(expiredThreeDaysAgo))
                        .addValue("cId", k2CompanyId)
        );

        // Lectura incluye headers de gracia
        mockMvc.perform(get("/api/v1/suscripcion/actual")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isOk())
                .andExpect(header().string(SubscriptionGuardInterceptor.HEADER_STATUS, "GRACIA"))
                .andExpect(header().string(SubscriptionGuardInterceptor.HEADER_GRACE_DAYS_LEFT, "4"))
                .andExpect(jsonPath("$.estado").value("GRACIA"))
                .andExpect(jsonPath("$.dias_gracia_restantes").value(4))
                .andExpect(jsonPath("$.solo_lectura").value(false));

        // Escritura también opera normalmente con headers de gracia
        mockMvc.perform(post("/api/v1/clientes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Cliente En Gracia","limite_credito":10000,"estado_credito_config_id":%d}
                                """.formatted(estadoCreditoActivoId)))
                .andExpect(status().isCreated())
                .andExpect(header().string(SubscriptionGuardInterceptor.HEADER_STATUS, "GRACIA"))
                .andExpect(header().string(SubscriptionGuardInterceptor.HEADER_GRACE_DAYS_LEFT, "4"));
    }

    @Test
    @Order(5)
    void suspendedState_blocksWritesWith402AllowsReadsAuthAndSuperAdmin() throws Exception {
        // Estado persistido en ACTIVA pero venció hace 10 días (dias_gracia = 7 -> SUSPENDIDA al vuelo)
        Instant expiredTenDaysAgo = Instant.now().minus(10, ChronoUnit.DAYS);
        jdbc.update(
                "UPDATE suscripciones SET estado = 'ACTIVA', fecha_vencimiento = :fv, dias_gracia = 7 WHERE company_id = :cId",
                new MapSqlParameterSource()
                        .addValue("fv", Timestamp.from(expiredTenDaysAgo))
                        .addValue("cId", k2CompanyId)
        );

        // Escrituras bloqueadas con 402 SUBSCRIPTION_SUSPENDED
        mockMvc.perform(post("/api/v1/ventas")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.code").value("SUBSCRIPTION_SUSPENDED"))
                .andExpect(jsonPath("$.fecha_vencimiento").isNotEmpty());

        mockMvc.perform(post("/api/v1/clientes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Bloqueado","limite_credito":1000,"estado_credito_config_id":%d}
                                """.formatted(estadoCreditoActivoId)))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.code").value("SUBSCRIPTION_SUSPENDED"));

        // Lecturas (GET) siguen respondiendo 200 OK
        mockMvc.perform(get("/api/v1/ventas")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/clientes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/suscripcion/actual")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("SUSPENDIDA"))
                .andExpect(jsonPath("$.solo_lectura").value(true));

        // /api/v1/auth/** queda excluido incluso siendo POST
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"admin_base","password":"test1234"}
                                """))
                .andExpect(status().isOk());

        // SUPER_ADMIN nunca queda bloqueado por el estado de suscripción de una sucursal
        String superAdminToken = jwtService.generateToken(
                new AuthenticatedUser(999L, k2CompanyId, "superadmin", "Dueño PAUSA", "SUPER_ADMIN")
        );
        mockMvc.perform(post("/api/v1/clientes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(superAdminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Cliente SuperAdmin","limite_credito":5000,"estado_credito_config_id":%d}
                                """.formatted(estadoCreditoActivoId)))
                .andExpect(status().isCreated());
    }

    private Long createEmployeeAndReturnId(String token, String nombre) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/empleados")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"%s","rol_operativo":"CAJERO"}
                                """.formatted(nombre)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
        assertThat(json.get("id").asLong()).isPositive();
        return json.get("id").asLong();
    }

    private String loginAndGetToken(String username, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"%s"}
                                """.formatted(username, password)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("token").asText();
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private static String envOrDefault(String key, String fallback) {
        String val = System.getenv(key);
        return (val != null && !val.isBlank()) ? val : fallback;
    }
}
