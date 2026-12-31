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
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests de seguridad e integración de US-SUS-04 (Panel privado SUPER_ADMIN)
 * sobre PostgreSQL real en el esquema aislado 'pausa_superadmin_test' con Flyway V1..V7.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@ContextConfiguration(initializers = SuperAdminSubscriptionIntegrationTest.IsolatedSchemaInitializer.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class SuperAdminSubscriptionIntegrationTest {

    private static final String TEST_SCHEMA = "pausa_superadmin_test";
    private static final String SUPER_ADMIN_EMAIL = "superadmin@pausa.local";
    private static final String SUPER_ADMIN_PASS = "SuperSecret123!";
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
                    "pausa.safebox.scheduler.enabled=false",
                    "pausa.super-admin.email=" + SUPER_ADMIN_EMAIL,
                    "pausa.super-admin.password=" + SUPER_ADMIN_PASS
            ).applyTo(context.getEnvironment());
        }
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private NamedParameterJdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private PlanRepositoryPort planRepositoryPort;
    @Autowired private SubscriptionRepositoryPort subscriptionRepositoryPort;

    private String adminToken;
    private String cajeroToken;
    private String superAdminToken;
    private Long superAdminUserId;

    private Long k1CompanyId;
    private Long kTrialCompanyId;
    private Long kExpiredCompanyId;
    private Long kActiveSoonCompanyId;

    @BeforeAll
    void setUp() throws Exception {
        String encodedPass = passwordEncoder.encode("test1234");
        jdbc.update(
                "UPDATE usuarios SET password_hash = :hash WHERE LOWER(username) = 'admin'",
                new MapSqlParameterSource("hash", encodedPass)
        );
        k1CompanyId = jdbc.queryForObject("SELECT id FROM companies ORDER BY id ASC LIMIT 1", Map.of(), Long.class);

        // Usuario CAJERO de kiosco 1
        jdbc.update(
                "INSERT INTO usuarios (company_id, nombre, username, email, password_hash, rol, visible) "
                        + "VALUES (:companyId, 'Cajero Uno', 'cajero1', 'cajero1@test.local', :hash, 'CAJERO', TRUE)",
                new MapSqlParameterSource().addValue("companyId", k1CompanyId).addValue("hash", encodedPass)
        );

        Plan trialPlan = planRepositoryPort.findPlanByCodigo("TRIAL").orElseThrow();
        Plan basePlan = planRepositoryPort.findPlanByCodigo("BASE").orElseThrow();
        Plan proPlan = planRepositoryPort.findPlanByCodigo("PRO").orElseThrow();

        Instant now = Instant.now();

        // Kiosco Trial (vence en 4 días -> entra en KPI por_vencer_7d y en_trial)
        kTrialCompanyId = createKioskWithAdmin("Kiosco Norte Trial", "norte@test.local", "admin_norte", encodedPass);
        subscriptionRepositoryPort.save(new Suscripcion(
                null, kTrialCompanyId, trialPlan.id(), trialPlan,
                EstadoSuscripcion.TRIAL, now.minus(10, ChronoUnit.DAYS), now.plus(4, ChronoUnit.DAYS),
                7, Map.of(), now
        ));

        // Kiosco vencido hace 20 días (estado efectivo SUSPENDIDA)
        kExpiredCompanyId = createKioskWithAdmin("Kiosco Sur Vencido", "sur@test.local", "admin_sur", encodedPass);
        subscriptionRepositoryPort.save(new Suscripcion(
                null, kExpiredCompanyId, basePlan.id(), basePlan,
                EstadoSuscripcion.ACTIVA, now.minus(50, ChronoUnit.DAYS), now.minus(20, ChronoUnit.DAYS),
                7, Map.of(), now
        ));

        // Kiosco Activo próximo a vencer en 10 días (para probar renovación anticipada)
        kActiveSoonCompanyId = createKioskWithAdmin("Kiosco Este Pro", "este@test.local", "admin_este", encodedPass);
        subscriptionRepositoryPort.save(new Suscripcion(
                null, kActiveSoonCompanyId, proPlan.id(), proPlan,
                EstadoSuscripcion.ACTIVA, now.minus(20, ChronoUnit.DAYS), now.plus(10, ChronoUnit.DAYS),
                7, Map.of(), now
        ));

        // Verificar que SuperAdminBootstrapInitializer creó el usuario SUPER_ADMIN por env/props
        superAdminUserId = jdbc.queryForObject(
                "SELECT id FROM usuarios WHERE LOWER(email) = :email AND rol = 'SUPER_ADMIN'",
                new MapSqlParameterSource("email", SUPER_ADMIN_EMAIL),
                Long.class
        );
        assertThat(superAdminUserId).isPositive();

        adminToken = loginAndGetToken("admin", "test1234");
        cajeroToken = loginAndGetToken("cajero1", "test1234");
        superAdminToken = loginAndGetToken(SUPER_ADMIN_EMAIL, SUPER_ADMIN_PASS);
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
    void security_adminAndCajeroGet403OnAllFiveSuperAdminEndpoints() throws Exception {
        for (String token : new String[]{adminToken, cajeroToken}) {
            mockMvc.perform(get("/api/v1/super-admin/kioscos")
                            .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                    .andExpect(status().isForbidden());

            mockMvc.perform(post("/api/v1/super-admin/kioscos/" + k1CompanyId + "/renovar")
                            .header(HttpHeaders.AUTHORIZATION, bearer(token))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"dias":30,"referencia_pago":"X","motivo":"Intento no autorizado"}
                                    """))
                    .andExpect(status().isForbidden());

            mockMvc.perform(patch("/api/v1/super-admin/kioscos/" + k1CompanyId + "/plan")
                            .header(HttpHeaders.AUTHORIZATION, bearer(token))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"plan_codigo":"BASE","motivo":"Intento"}
                                    """))
                    .andExpect(status().isForbidden());

            mockMvc.perform(post("/api/v1/super-admin/kioscos/" + k1CompanyId + "/estado")
                            .header(HttpHeaders.AUTHORIZATION, bearer(token))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"estado":"SUSPENDIDA","motivo":"Intento"}
                                    """))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/v1/super-admin/kioscos/" + k1CompanyId + "/historial")
                            .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                    .andExpect(status().isForbidden());
        }

        // SUPER_ADMIN accede correctamente
        mockMvc.perform(get("/api/v1/super-admin/kioscos")
                        .header(HttpHeaders.AUTHORIZATION, bearer(superAdminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kpis.total_kioscos").value(4))
                .andExpect(jsonPath("$.kpis.activos").value(2))
                .andExpect(jsonPath("$.kpis.en_trial").value(1))
                .andExpect(jsonPath("$.kpis.por_vencer_7d").value(1))
                .andExpect(jsonPath("$.kpis.suspendidos").value(1));

        // SUPER_ADMIN no aparece en /api/v1/auth/operadores del kiosco 1
        mockMvc.perform(get("/api/v1/auth/operadores")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].rol", org.hamcrest.Matchers.not(hasItem("SUPER_ADMIN"))));
    }

    @Test
    @Order(2)
    void listKiosks_supportsCombinedFiltersAndPagination() throws Exception {
        // Filtro por estado=TRIAL y venceEnDias=7 y q=norte@test.local
        mockMvc.perform(get("/api/v1/super-admin/kioscos")
                        .param("estado", "TRIAL")
                        .param("venceEnDias", "7")
                        .param("q", "norte@test.local")
                        .header(HttpHeaders.AUTHORIZATION, bearer(superAdminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total_elements").value(1))
                .andExpect(jsonPath("$.items[0].company_id").value(kTrialCompanyId.intValue()))
                .andExpect(jsonPath("$.items[0].estado_efectivo").value("TRIAL"));

        // Filtro por estado=SUSPENDIDA
        mockMvc.perform(get("/api/v1/super-admin/kioscos")
                        .param("estado", "SUSPENDIDA")
                        .header(HttpHeaders.AUTHORIZATION, bearer(superAdminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total_elements").value(1))
                .andExpect(jsonPath("$.items[0].company_id").value(kExpiredCompanyId.intValue()));

        // Paginación size=2 page=0 -> 2 items, total_pages=2
        mockMvc.perform(get("/api/v1/super-admin/kioscos")
                        .param("page", "0")
                        .param("size", "2")
                        .header(HttpHeaders.AUTHORIZATION, bearer(superAdminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.total_elements").value(4))
                .andExpect(jsonPath("$.total_pages").value(2));
    }

    @Test
    @Order(3)
    void renewSubscription_earlyExtendsFromExpirationAndExpiredStartsFromNow() throws Exception {
        Instant beforeTest = Instant.now();

        // Renovación anticipada: tenía +10 días + 30 días => ~40 días desde now
        MvcResult earlyRes = mockMvc.perform(post("/api/v1/super-admin/kioscos/" + kActiveSoonCompanyId + "/renovar")
                        .header(HttpHeaders.AUTHORIZATION, bearer(superAdminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"dias":30,"referencia_pago":"MP-EARLY-1","motivo":"Renovacion anticipada"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado_efectivo").value("ACTIVA"))
                .andReturn();
        Instant earlyExp = Instant.parse(readJson(earlyRes).get("fecha_vencimiento").asText());
        assertThat(Duration.between(beforeTest, earlyExp).toDays()).isBetween(39L, 41L);

        // Renovación vencida: estaba vencido hace 20 días + 30 días => ~30 días desde now (no ~10)
        MvcResult expiredRes = mockMvc.perform(post("/api/v1/super-admin/kioscos/" + kExpiredCompanyId + "/renovar")
                        .header(HttpHeaders.AUTHORIZATION, bearer(superAdminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"dias":30,"referencia_pago":"MP-EXP-2","motivo":"Regularizacion"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado_efectivo").value("ACTIVA"))
                .andReturn();
        Instant expiredNewExp = Instant.parse(readJson(expiredRes).get("fecha_vencimiento").asText());
        assertThat(Duration.between(beforeTest, expiredNewExp).toDays()).isBetween(29L, 31L);

        // Historial guarda referencia_pago, dias_agregados y actor_user_id del SUPER_ADMIN
        mockMvc.perform(get("/api/v1/super-admin/kioscos/" + kExpiredCompanyId + "/historial")
                        .header(HttpHeaders.AUTHORIZATION, bearer(superAdminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].tipo_evento").value("RENOVACION"))
                .andExpect(jsonPath("$[0].dias_agregados").value(30))
                .andExpect(jsonPath("$[0].referencia_pago").value("MP-EXP-2"))
                .andExpect(jsonPath("$[0].actor_user_id").value(superAdminUserId.intValue()));
    }

    @Test
    @Order(4)
    void planOverridesStatusChangesAndHistoryOrdering() throws Exception {
        // 1) Cambio de plan PRO -> BASE con override catalogo_maestro=true
        mockMvc.perform(patch("/api/v1/super-admin/kioscos/" + k1CompanyId + "/plan")
                        .header(HttpHeaders.AUTHORIZATION, bearer(superAdminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "plan_codigo": "BASE",
                                  "overrides_features": {"catalogo_maestro": true},
                                  "motivo": "Add-on catalogo maestro"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plan_codigo").value("BASE"))
                .andExpect(jsonPath("$.overrides_features.catalogo_maestro").value(true))
                .andExpect(jsonPath("$.features_efectivas.catalogo_maestro").value(true))
                .andExpect(jsonPath("$.features_efectivas.reportes_bi").value(false));

        // 2) Solo override sobre mismo plan BASE -> evento OVERRIDE_FEATURE
        mockMvc.perform(patch("/api/v1/super-admin/kioscos/" + k1CompanyId + "/plan")
                        .header(HttpHeaders.AUTHORIZATION, bearer(superAdminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "plan_codigo": "BASE",
                                  "overrides_features": {"catalogo_maestro": true, "reportes_bi": true},
                                  "motivo": "Habilitar BI temporal"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.features_efectivas.reportes_bi").value(true));

        // 3) Suspensión manual de kiosco 1 (misma sucursal del SUPER_ADMIN)
        mockMvc.perform(post("/api/v1/super-admin/kioscos/" + k1CompanyId + "/estado")
                        .header(HttpHeaders.AUTHORIZATION, bearer(superAdminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"estado":"SUSPENDIDA","motivo":"Falta de pago"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado_efectivo").value("SUSPENDIDA"))
                .andExpect(jsonPath("$.solo_lectura").value(true));

        // SUPER_ADMIN sigue pudiendo operar aunque su company_id=1 esté SUSPENDIDA
        mockMvc.perform(post("/api/v1/super-admin/kioscos/" + k1CompanyId + "/estado")
                        .header(HttpHeaders.AUTHORIZATION, bearer(superAdminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"estado":"ACTIVA","motivo":"Comprobante verificado"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado_efectivo").value("ACTIVA"))
                .andExpect(jsonPath("$.solo_lectura").value(false));

        // Historial en orden DESC (más reciente primero)
        mockMvc.perform(get("/api/v1/super-admin/kioscos/" + k1CompanyId + "/historial")
                        .header(HttpHeaders.AUTHORIZATION, bearer(superAdminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].tipo_evento").value("REACTIVACION"))
                .andExpect(jsonPath("$[1].tipo_evento").value("SUSPENSION"))
                .andExpect(jsonPath("$[2].tipo_evento").value("OVERRIDE_FEATURE"))
                .andExpect(jsonPath("$[3].tipo_evento").value("CAMBIO_PLAN"));
    }

    @Test
    @Order(5)
    void validationErrors_return400ForInvalidDaysPlanAndEmptyMotivo() throws Exception {
        for (int badDays : new int[]{0, -5, 731}) {
            mockMvc.perform(post("/api/v1/super-admin/kioscos/" + k1CompanyId + "/renovar")
                            .header(HttpHeaders.AUTHORIZATION, bearer(superAdminToken))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"dias":%d,"motivo":"Test invalido"}
                                    """.formatted(badDays)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("SUB_INVALID_RENEW_DAYS"));
        }

        // Plan inexistente
        mockMvc.perform(patch("/api/v1/super-admin/kioscos/" + k1CompanyId + "/plan")
                        .header(HttpHeaders.AUTHORIZATION, bearer(superAdminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"plan_codigo":"ENTERPRISE_NO_EXISTE","motivo":"Test"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SUB_INVALID_PLAN"));

        // Plan inactivo
        jdbc.update(
                "INSERT INTO planes (codigo, nombre, precio_mensual, features, activo) "
                        + "VALUES ('LEGACY', 'Plan Legacy', 0, '{}'::jsonb, FALSE) "
                        + "ON CONFLICT (codigo) DO UPDATE SET activo = FALSE",
                Map.of()
        );
        mockMvc.perform(patch("/api/v1/super-admin/kioscos/" + k1CompanyId + "/plan")
                        .header(HttpHeaders.AUTHORIZATION, bearer(superAdminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"plan_codigo":"LEGACY","motivo":"Test"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SUB_INVALID_PLAN"));

        // Motivo vacío al suspender/reactivar
        mockMvc.perform(post("/api/v1/super-admin/kioscos/" + k1CompanyId + "/estado")
                        .header(HttpHeaders.AUTHORIZATION, bearer(superAdminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"estado":"SUSPENDIDA","motivo":"   "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SUB_MOTIVO_REQUIRED"));

        // Estado inválido
        mockMvc.perform(post("/api/v1/super-admin/kioscos/" + k1CompanyId + "/estado")
                        .header(HttpHeaders.AUTHORIZATION, bearer(superAdminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"estado":"PAUSADA","motivo":"Motivo valido"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SUB_INVALID_STATUS"));
    }

    private Long createKioskWithAdmin(String companyName, String email, String username, String encodedPass) {
        Long companyId = jdbc.queryForObject(
                "INSERT INTO companies (nombre, direccion, activo) VALUES (:nombre, 'Dir Test', TRUE) RETURNING id",
                new MapSqlParameterSource("nombre", companyName),
                Long.class
        );
        jdbc.update(
                "INSERT INTO usuarios (company_id, nombre, username, email, password_hash, rol, visible) "
                        + "VALUES (:companyId, :nombre, :username, :email, :hash, 'ADMIN', TRUE)",
                new MapSqlParameterSource()
                        .addValue("companyId", companyId)
                        .addValue("nombre", "Admin " + companyName)
                        .addValue("username", username)
                        .addValue("email", email)
                        .addValue("hash", encodedPass)
        );
        return companyId;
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
