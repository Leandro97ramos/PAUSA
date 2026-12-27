package com.pausa.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pausa.api.shared.infrastructure.security.JwtService;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Suite integral de aislamiento Multi-Kiosco (Kiosco 1 vs. Kiosco 2) sobre PostgreSQL real
 * con Flyway V1..V5 en un esquema aislado ('pausa_mt_test') que se elimina al finalizar.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@ContextConfiguration(initializers = MultiTenantIsolationTest.IsolatedSchemaInitializer.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class MultiTenantIsolationTest {

    private static final String TEST_SCHEMA = "pausa_mt_test";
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
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @SuppressWarnings("unused")
    @Autowired
    private JwtService jwtService;

    private String k1Token;
    private String k2Token;
    private Long k1UserId;
    private Long k2UserId;
    private Long k2CompanyId;

    private Long tipoTurnoMananaId;
    private Long metodoEfectivoId;
    private Long metodoFiadoId;
    private Long marcaCocaId;
    private Long categoriaBebidasId;
    private Long unidadUnidadId;
    private Long iva21Id;
    private Long motivoIngresoId;
    private Long motivoEgresoId;
    private Long estadoCreditoActivoId;

    // Estado compartido entre pasos ordenados
    private Long k1JuanId;
    private Long k2JuanId;
    private Long k1JornadaId;
    private Long k1TurnoId;
    private Long k1ProductIdForSales;
    private Long k1SupplierId;

    @BeforeAll
    void setUpTenantsAndTokens() throws Exception {
        String encodedPass = passwordEncoder.encode("test1234");

        // Actualizar clave de admin (Kiosco 1, creado por V2)
        k1UserId = jdbc.queryForObject(
                "UPDATE usuarios SET password_hash = :hash WHERE LOWER(username) = 'admin' RETURNING id",
                new MapSqlParameterSource("hash", encodedPass),
                Long.class
        );

        // Crear Kiosco 2 y usuario admin2
        k2CompanyId = jdbc.queryForObject(
                "INSERT INTO companies (nombre, direccion, activo) VALUES ('PAUSA Kiosco 2', 'Sucursal 2 Test', TRUE) RETURNING id",
                new MapSqlParameterSource(),
                Long.class
        );
        k2UserId = jdbc.queryForObject(
                "INSERT INTO usuarios (company_id, nombre, username, email, password_hash, rol, visible) "
                        + "VALUES (:companyId, 'Administrador Kiosco 2', 'admin2', 'admin2@test.local', :hash, 'ADMIN', TRUE) RETURNING id",
                new MapSqlParameterSource()
                        .addValue("companyId", k2CompanyId)
                        .addValue("hash", encodedPass),
                Long.class
        );

        // Obtener JWT reales mediante /api/v1/auth/login
        k1Token = loginAndGetToken("admin", "test1234");
        k2Token = loginAndGetToken("admin2", "test1234");

        // Resolver IDs de catálogos globales V2
        tipoTurnoMananaId = findGlobalConfigId("TIPO_TURNO", "MANANA");
        metodoEfectivoId = findGlobalConfigId("METODOS_PAGO", "EFECTIVO");
        metodoFiadoId = findGlobalConfigId("METODOS_PAGO", "FIADO");
        marcaCocaId = findGlobalConfigId("MARCAS", "COCA_COLA");
        categoriaBebidasId = findGlobalConfigId("CATEGORIAS", "BEBIDAS");
        unidadUnidadId = findGlobalConfigId("UNIDADES_MEDIDA", "UNIDAD");
        iva21Id = findGlobalConfigId("ALICUOTAS_IVA", "IVA_21");
        motivoIngresoId = findGlobalConfigId("MOTIVO_INGRESO", "INGRESO_CAMBIO");
        motivoEgresoId = findGlobalConfigId("MOTIVO_EGRESO", "GASTOS_LOCAL");
        estadoCreditoActivoId = findGlobalConfigId("ESTADO_CREDITO", "ACTIVO");
    }

    @AfterAll
    void tearDownSchema() {
        try (Connection conn = DriverManager.getConnection(DEV_BASE_URL, DB_USER, DB_PASS);
             Statement st = conn.createStatement()) {
            st.execute("DROP SCHEMA IF EXISTS " + TEST_SCHEMA + " CASCADE");
        } catch (Exception ignored) {
            // Ignorar si la limpieza fallara al finalizar JVM
        }
    }

    @Test
    @Order(1)
    void employeesIsolation_sameNameAllowedAndCrossTenantBlocked() throws Exception {
        // Ambos kioscos pueden crear un empleado llamado "Juan" sin colisión
        MvcResult k1Res = mockMvc.perform(post("/api/v1/empleados")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Juan","rol_operativo":"CAJERO"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Juan"))
                .andReturn();
        k1JuanId = readJson(k1Res).get("id").asLong();

        MvcResult k2Res = mockMvc.perform(post("/api/v1/empleados")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Juan","rol_operativo":"ENCARGADO"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Juan"))
                .andReturn();
        k2JuanId = readJson(k2Res).get("id").asLong();

        assertThat(k1JuanId).isNotEqualTo(k2JuanId);

        // K1 lista únicamente sus empleados (no ve k2JuanId)
        mockMvc.perform(get("/api/v1/empleados")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(k1JuanId.intValue())))
                .andExpect(jsonPath("$[*].id", not(hasItem(k2JuanId.intValue()))));

        // K1 no puede editar ni desactivar empleado de K2
        mockMvc.perform(put("/api/v1/empleados/" + k2JuanId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Juan Hackeado","rol_operativo":"ADMIN"}
                                """))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/v1/empleados/" + k2JuanId + "/deactivate")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isNotFound());

        // K1 no puede iniciar jornada con un empleado de K2
        mockMvc.perform(post("/api/v1/jornadas/iniciar")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipo_turno_config_id":%d,"empleado_id":%d,"fondo_inicial":10000}
                                """.formatted(tipoTurnoMananaId, k2JuanId)))
                .andExpect(status().isNotFound());
    }

    @Test
    @Order(2)
    void simultaneousBusinessDaysAndShiftsIsolation() throws Exception {
        // K1 inicia su jornada con su "Juan"
        MvcResult k1Day = mockMvc.perform(post("/api/v1/jornadas/iniciar")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipo_turno_config_id":%d,"empleado_id":%d,"fondo_inicial":10000}
                                """.formatted(tipoTurnoMananaId, k1JuanId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.abierta").value(true))
                .andExpect(jsonPath("$.turno_activo.saldo_inicial").value(10000.0))
                .andReturn();
        JsonNode k1DayJson = readJson(k1Day);
        k1JornadaId = k1DayJson.get("jornada").get("id").asLong();
        k1TurnoId = k1DayJson.get("turno_activo").get("turno_id").asLong();

        // K2 inicia su propia jornada simultáneamente con su "Juan"
        MvcResult k2Day = mockMvc.perform(post("/api/v1/jornadas/iniciar")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipo_turno_config_id":%d,"empleado_id":%d,"fondo_inicial":5000}
                                """.formatted(tipoTurnoMananaId, k2JuanId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.abierta").value(true))
                .andExpect(jsonPath("$.turno_activo.saldo_inicial").value(5000.0))
                .andReturn();
        long k2JornadaId = readJson(k2Day).get("jornada").get("id").asLong();
        assertThat(k2JornadaId).isNotEqualTo(k1JornadaId);

        // Cada kiosco ve su propia jornada/turno actual
        mockMvc.perform(get("/api/v1/jornadas/actual")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jornada.id").value(k1JornadaId.intValue()));

        mockMvc.perform(get("/api/v1/turnos/actual")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jornada_id").value(k2JornadaId))
                .andExpect(jsonPath("$.saldo_inicial").value(5000.0));

        // K2 no puede consultar resumen de jornada de K1
        mockMvc.perform(get("/api/v1/jornadas/" + k1JornadaId + "/resumen")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isNotFound());

        // K1 no puede relevar usando un empleado de K2
        mockMvc.perform(post("/api/v1/turnos/relevo")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "saldo_final_real": 10000,
                                  "tipo_turno_config_id": %d,
                                  "empleado_entrante_id": %d,
                                  "migrar_caja": true
                                }
                                """.formatted(tipoTurnoMananaId, k2JuanId)))
                .andExpect(status().isNotFound());
    }

    @Test
    @Order(3)
    void salesCreditTreasuryAndReportsIsolation() throws Exception {
        // K1 crea proveedor, cliente con crédito y producto propio
        MvcResult supRes = mockMvc.perform(post("/api/v1/proveedores")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Prov K1","cuit":"30-11111111-1"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        k1SupplierId = readJson(supRes).get("id").asLong();

        MvcResult custRes = mockMvc.perform(post("/api/v1/clientes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Cliente K1","limite_credito":50000,"estado_credito_config_id":%d}
                                """.formatted(estadoCreditoActivoId)))
                .andExpect(status().isCreated())
                .andReturn();
        long k1CustomerId = readJson(custRes).get("id").asLong();

        MvcResult prodRes = mockMvc.perform(post("/api/v1/products")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("7791000000001", "Producto Solo K1", marcaCocaId,
                                "1000.00", "20.00", k1SupplierId)))
                .andExpect(status().isCreated())
                .andReturn();
        k1ProductIdForSales = readJson(prodRes).get("id").asLong();

        // K1 registra venta catalogada en EFECTIVO ($3000) + venta rápida F10 ($1500) + venta fiada ($2000)
        MvcResult saleRes = mockMvc.perform(post("/api/v1/ventas")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "items":[
                                    {"producto_id":%d,"es_rapido":false,"cantidad":2,"precio_unitario":1500.00},
                                    {"descripcion":"Varios F10 K1","es_rapido":true,"cantidad":1,"precio_unitario":1500.00}
                                  ],
                                  "pagos":[
                                    {"metodo_pago_config_id":%d,"monto":4500.00}
                                  ]
                                }
                                """.formatted(k1ProductIdForSales, metodoEfectivoId)))
                .andExpect(status().isCreated())
                .andReturn();
        long k1SaleId = readJson(saleRes).get("venta").get("id").asLong();

        mockMvc.perform(post("/api/v1/ventas")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "cliente_id":%d,
                                  "items":[{"producto_id":%d,"es_rapido":false,"cantidad":1,"precio_unitario":2000.00}],
                                  "pagos":[{"metodo_pago_config_id":%d,"monto":2000.00}]
                                }
                                """.formatted(k1CustomerId, k1ProductIdForSales, metodoFiadoId)))
                .andExpect(status().isCreated());

        // K1 obtiene venta rápida pendiente F10
        MvcResult quickRes = mockMvc.perform(get("/api/v1/ventas/rapidas?estado=EN_ESPERA")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andReturn();
        long k1QuickSaleId = readJson(quickRes).get(0).get("id").asLong();

        // K1 cobra abono en CC ($500), registra ingreso ($1000), egreso ($400) y retiro caja fuerte ($1000)
        mockMvc.perform(post("/api/v1/clientes/" + k1CustomerId + "/pagos")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"monto":500,"metodo_pago_config_id":%d,"descripcion":"Abono K1"}
                                """.formatted(metodoEfectivoId)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/tesoreria/movimientos")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"es_ingreso":true,"monto":1000,"descripcion":"Cambio K1","destino":"CAJA_LOCAL","tipo_movimiento_config_id":%d}
                                """.formatted(motivoIngresoId)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/tesoreria/movimientos")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"es_ingreso":false,"monto":400,"descripcion":"Gasto K1","destino":"CAJA_LOCAL","tipo_movimiento_config_id":%d}
                                """.formatted(motivoEgresoId)))
                .andExpect(status().isCreated());

        MvcResult retiroRes = mockMvc.perform(post("/api/v1/tesoreria/caja-fuerte/retiro")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"monto":1000,"observaciones":"Retiro K1"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long k1RetiroId = readJson(retiroRes).get("retiro_id").asLong();

        // ---------------- VERIFICACIONES DE AISLAMIENTO DESDE KIOSCO 2 ----------------

        // Ventas y F10
        mockMvc.perform(get("/api/v1/ventas?soloTurnoActual=false")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/v1/ventas/" + k1SaleId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/ventas/" + k1SaleId + "/devolucion")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "motivo_devolucion_config_id": %d,
                                  "metodo_reintegro_config_id": %d,
                                  "reintegrar_stock": false,
                                  "items_devueltos": [{"detalle_venta_id": 1, "cantidad": 1, "monto_reintegro": 100}]
                                }
                                """.formatted(findGlobalConfigId("MOTIVO_DEVOLUCION", "ERROR_CARGA"), metodoEfectivoId)))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/ventas/rapidas")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(post("/api/v1/ventas/rapidas/" + k1QuickSaleId + "/conciliar")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accion":"VENTA_SUELTA"}
                                """))
                .andExpect(status().isNotFound());

        // K2 no puede vender producto de K1 ni asociar cliente de K1 en venta en EFECTIVO
        mockMvc.perform(post("/api/v1/ventas")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "items":[{"producto_id":%d,"es_rapido":false,"cantidad":1,"precio_unitario":1500.00}],
                                  "pagos":[{"metodo_pago_config_id":%d,"monto":1500.00}]
                                }
                                """.formatted(k1ProductIdForSales, metodoEfectivoId)))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/ventas")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "cliente_id":%d,
                                  "items":[{"descripcion":"F10 K2","es_rapido":true,"cantidad":1,"precio_unitario":1000.00}],
                                  "pagos":[{"metodo_pago_config_id":%d,"monto":1000.00}]
                                }
                                """.formatted(k1CustomerId, metodoEfectivoId)))
                .andExpect(status().isNotFound());

        // Clientes y Proveedores
        mockMvc.perform(get("/api/v1/clientes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(get("/api/v1/clientes/" + k1CustomerId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/v1/clientes/" + k1CustomerId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Hack"}
                                """))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/v1/clientes/" + k1CustomerId + "/deactivate")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/clientes/" + k1CustomerId + "/movimientos")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/clientes/" + k1CustomerId + "/pagos")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"monto":100,"metodo_pago_config_id":%d}
                                """.formatted(metodoEfectivoId)))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/proveedores")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(get("/api/v1/proveedores/" + k1SupplierId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/v1/proveedores/" + k1SupplierId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Hack"}
                                """))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/v1/proveedores/" + k1SupplierId + "/deactivate")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isNotFound());

        // Tesorería y Caja Fuerte de K2 están en 0 respecto a K1
        mockMvc.perform(get("/api/v1/tesoreria/caja-actual")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ventas_efectivo").value(0))
                .andExpect(jsonPath("$.ingresos_manuales").value(0))
                .andExpect(jsonPath("$.egresos_manuales").value(0))
                .andExpect(jsonPath("$.abonos_fiados_efectivo").value(0))
                .andExpect(jsonPath("$.retiros_caja_fuerte").value(0))
                .andExpect(jsonPath("$.efectivo_teorico").value(5000.0))
                .andExpect(jsonPath("$.movimientos", hasSize(0)));

        mockMvc.perform(get("/api/v1/tesoreria/caja-fuerte/retiros")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total_acumulado").value(0))
                .andExpect(jsonPath("$.retiros", hasSize(0)));

        mockMvc.perform(post("/api/v1/tesoreria/caja-fuerte/retiros/" + k1RetiroId + "/reintentar")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isNotFound());

        // Reportes BI de K2 deben dar 0 / vacío (incluso intentando filtrar por turnoId/userId de K1)
        mockMvc.perform(get("/api/v1/reportes/resumen")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kpis.total_ventas_netas").value(0))
                .andExpect(jsonPath("$.kpis.costo_mercaderia").value(0))
                .andExpect(jsonPath("$.kpis.ganancia_bruta").value(0))
                .andExpect(jsonPath("$.kpis.cantidad_operaciones").value(0))
                .andExpect(jsonPath("$.serie_diaria", hasSize(0)))
                .andExpect(jsonPath("$.medios_pago", hasSize(0)));

        mockMvc.perform(get("/api/v1/reportes/resumen")
                        .param("turnoId", String.valueOf(k1TurnoId))
                        .param("userId", String.valueOf(k1UserId))
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kpis.cantidad_operaciones").value(0))
                .andExpect(jsonPath("$.kpis.total_ventas_netas").value(0));

        mockMvc.perform(get("/api/v1/reportes/ranking-productos")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/v1/reportes/medios-pago")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/v1/reportes/valorizacion-stock")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total_productos_activos").value(0))
                .andExpect(jsonPath("$.capital_a_costo").value(0))
                .andExpect(jsonPath("$.valor_venta_lista_1").value(0))
                .andExpect(jsonPath("$.top_stock_critico", hasSize(0)));
    }

    @Test
    @Order(4)
    void inventoryAndCsvIsolation_sameBarcodeDifferentCostStockAndSharedElementProtection() throws Exception {
        // K1 crea una marca privada (company_id = 1)
        MvcResult privBrandRes = mockMvc.perform(post("/api/v1/configuraciones/detalles")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "headerCode": "MARCAS",
                                  "global": false,
                                  "nombre": "Marca Privada K1",
                                  "codigo": "PRIVADA_K1"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long k1PrivateBrandId = readJson(privBrandRes).get("id").asLong();

        // K2 no ve la marca privada de K1, no puede editarla ni usarla como parentId
        mockMvc.perform(get("/api/v1/configuraciones/catalogo/MARCAS")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id", not(hasItem((int) k1PrivateBrandId))));

        mockMvc.perform(put("/api/v1/configuraciones/detalles/" + k1PrivateBrandId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Hack K2"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/configuraciones/detalles")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "headerCode": "MARCAS",
                                  "global": false,
                                  "nombre": "Submarca K2",
                                  "codigo": "SUBMARCA_K2",
                                  "parentId": %d
                                }
                                """.formatted(k1PrivateBrandId)))
                .andExpect(status().isForbidden());

        // K1 crea producto manual con marca privada y proveedor propio
        MvcResult k1ProdRes = mockMvc.perform(post("/api/v1/products")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("7790001112223", "Galletita Compartida", k1PrivateBrandId,
                                "1000.00", "20.00", k1SupplierId)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode k1Prod = readJson(k1ProdRes);
        long k1ProdId = k1Prod.get("id").asLong();
        long sharedElemId = k1Prod.get("elemento_id").asLong();

        // K2 intenta crear producto con proveedor de K1 -> 404
        mockMvc.perform(post("/api/v1/products")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("7790001112223", "Galletita Compartida", marcaCocaId,
                                "1500.00", "5.00", k1SupplierId)))
                .andExpect(status().isNotFound());

        // K2 crea producto manual con el MISMO codigo_barras, distinto costo/stock y marca global
        MvcResult k2ProdRes = mockMvc.perform(post("/api/v1/products")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("7790001112223", "Galletita Compartida", marcaCocaId,
                                "1500.00", "5.00", null)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode k2Prod = readJson(k2ProdRes);
        long k2ProdId = k2Prod.get("id").asLong();

        // Reutiliza el mismo elemento_id y sanea la marca privada a la global elegida por K2
        assertThat(k2Prod.get("elemento_id").asLong()).isEqualTo(sharedElemId);
        assertThat(k2Prod.get("marca_config_id").asLong()).isEqualTo(marcaCocaId);
        assertThat(k2Prod.get("marca_config_id").asLong()).isNotEqualTo(k1PrivateBrandId);

        // Importación CSV: ambos kioscos cargan el MISMO codigo_barras con distinto costo y stock
        String csvK1 = "codigo_barras,nombre,marca,categoria,unidad_medida,precio_costo,stock_actual\n"
                + "7790009998887,Agua CSV Compartida,Coca-Cola,Bebidas,Unidad,800,30\n";
        String csvK2 = "codigo_barras,nombre,marca,categoria,unidad_medida,precio_costo,stock_actual\n"
                + "7790009998887,Agua CSV Compartida,Coca-Cola,Bebidas,Unidad,1200,7\n";

        mockMvc.perform(multipart("/api/v1/products/importar-csv")
                        .file(new MockMultipartFile("file", "k1.csv", "text/csv", csvK1.getBytes(StandardCharsets.UTF_8)))
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.importados").value(1))
                .andExpect(jsonPath("$.errores").value(0));

        mockMvc.perform(multipart("/api/v1/products/importar-csv")
                        .file(new MockMultipartFile("file", "k2.csv", "text/csv", csvK2.getBytes(StandardCharsets.UTF_8)))
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.importados").value(1))
                .andExpect(jsonPath("$.errores").value(0));

        // Re-importar mismo barcode en K2 -> error por duplicado en la empresa
        mockMvc.perform(multipart("/api/v1/products/importar-csv")
                        .file(new MockMultipartFile("file", "k2dup.csv", "text/csv", csvK2.getBytes(StandardCharsets.UTF_8)))
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.importados").value(0))
                .andExpect(jsonPath("$.errores").value(1));

        // K1 no ve productos de K2 en listado ni puede leer/editar/desactivar/ver histórico de K2
        mockMvc.perform(get("/api/v1/products?size=50")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id", hasItem((int) k1ProdId)))
                .andExpect(jsonPath("$.items[*].id", not(hasItem((int) k2ProdId))));

        mockMvc.perform(get("/api/v1/products/" + k2ProdId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/v1/products/" + k2ProdId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateProductJson(0L, "7790001112223", "Galletita Compartida", marcaCocaId, "999.00", "1.00", null)))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/v1/products/" + k2ProdId + "/deactivate")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/products/" + k2ProdId + "/historico-precios")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isNotFound());

        // Ajuste masivo desde K1 apuntando al ID de K2 -> 0 actualizados
        mockMvc.perform(post("/api/v1/products/precios/masivo")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"porcentaje":10,"product_ids":[%d],"motivo":"TEST_AISLAMIENTO"}
                                """.formatted(k2ProdId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productosActualizados").value(0));

        // K1 edita solo costo y stock de su producto compartido -> K2 permanece intacto
        long k1Version = k1Prod.get("version").asLong();
        mockMvc.perform(put("/api/v1/products/" + k1ProdId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateProductJson(k1Version, "7790001112223", "Galletita Compartida", marcaCocaId,
                                "2000.00", "50.00", k1SupplierId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.precio_costo").value(2000.0));

        MvcResult k2AfterK1Edit = mockMvc.perform(get("/api/v1/products/" + k2ProdId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode k2AfterJson = readJson(k2AfterK1Edit);
        assertThat(new BigDecimal(k2AfterJson.get("precio_costo").asText())).isEqualByComparingTo("1500.00");
        assertThat(new BigDecimal(k2AfterJson.get("stock_actual").asText())).isEqualByComparingTo("5.00");

        // K1 intenta cambiar el nombre del elemento compartido -> 409 INV_SHARED_ELEMENT_IMMUTABLE
        long k1VersionAfter = k1Version + 1;
        mockMvc.perform(put("/api/v1/products/" + k1ProdId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateProductJson(k1VersionAfter, "7790001112223", "Nombre Cambiado Por K1", marcaCocaId,
                                "2000.00", "50.00", k1SupplierId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INV_SHARED_ELEMENT_IMMUTABLE"));

        // K1 desactiva su producto -> K2 sigue viendo el suyo visible = true
        mockMvc.perform(patch("/api/v1/products/" + k1ProdId + "/deactivate")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.visible").value(false));

        mockMvc.perform(get("/api/v1/products/" + k2ProdId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.visible").value(true));

        // Ingreso rápido de mercadería (reposición de stock): K2 no puede usar producto ni proveedor de K1 (404)
        mockMvc.perform(post("/api/v1/products/ingreso-stock")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "proveedorId": %d,
                                  "observacion": "Remito K2 ajeno",
                                  "items": [{"productoId": %d, "cantidadRecibida": 5}]
                                }
                                """.formatted(k1SupplierId, k2ProdId)))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/products/ingreso-stock")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "observacion": "Producto ajeno",
                                  "items": [{"productoId": %d, "cantidadRecibida": 5}]
                                }
                                """.formatted(k1ProductIdForSales)))
                .andExpect(status().isNotFound());

        // K2 ingresa 10 unidades en su propio producto con nuevo costo 1800 (margen 50% -> Lista 1 = 2700)
        mockMvc.perform(post("/api/v1/products/ingreso-stock")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "observacion": "Remito #500",
                                  "items": [{
                                    "productoId": %d,
                                    "cantidadRecibida": 10,
                                    "nuevoPrecioCosto": 1800.00,
                                    "actualizarPrecios": true
                                  }]
                                }
                                """.formatted(k2ProdId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productos_actualizados").value(1))
                .andExpect(jsonPath("$.total_unidades_ingresadas").value(10.0))
                .andExpect(jsonPath("$.monto_total_estimado").value(18000.0));

        // Verificar nuevo stock (5 + 10 = 15), nuevo costo (1800) y nueva Lista 1 (2700) en K2
        mockMvc.perform(get("/api/v1/products/" + k2ProdId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stock_actual").value(15.0))
                .andExpect(jsonPath("$.precio_costo").value(1800.0))
                .andExpect(jsonPath("$.precio_lista_1").value(2700.0));

        // Reactivación: K2 no puede reactivar producto oculto de K1 (404); K1 sí puede reactivarlo (200)
        mockMvc.perform(patch("/api/v1/products/" + k1ProdId + "/reactivate")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/v1/products/" + k1ProdId + "/reactivate")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.visible").value(true));

        // Alta de artículos genéricos sin código de barras: correlativo independiente por kiosco
        MvcResult k1Gen1 = mockMvc.perform(post("/api/v1/products")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("", "Pan Casero K1", marcaCocaId, "300.00", "5.00", null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigo_barras").value("INT-1-000001"))
                .andReturn();

        MvcResult k1Gen2 = mockMvc.perform(post("/api/v1/products")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("", "Factura Suelta K1", marcaCocaId, "250.00", "12.00", null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigo_barras").value("INT-1-000002"))
                .andReturn();

        MvcResult k2Gen1 = mockMvc.perform(post("/api/v1/products")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("", "Pan Casero K2", marcaCocaId, "350.00", "8.00", null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigo_barras").value("INT-" + k2CompanyId + "-000001"))
                .andReturn();

        assertThat(readJson(k1Gen1).get("elemento_id").asLong())
                .isNotEqualTo(readJson(k2Gen1).get("elemento_id").asLong());
        assertThat(readJson(k1Gen2).get("elemento_id").asLong())
                .isNotEqualTo(readJson(k1Gen1).get("elemento_id").asLong());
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

    private Long findGlobalConfigId(String headerCode, String detailCode) {
        return jdbc.queryForObject("""
                SELECT cd.id
                FROM configuracion_detalle cd
                JOIN configuracion_cabecera ch ON ch.id = cd.config_header_id
                WHERE ch.code = :headerCode
                  AND cd.code = :detailCode
                  AND cd.company_id IS NULL
                LIMIT 1
                """, new MapSqlParameterSource()
                .addValue("headerCode", headerCode)
                .addValue("detailCode", detailCode), Long.class);
    }

    private String productJson(
            String barcode,
            String nombre,
            Long marcaId,
            String costo,
            String stock,
            Long proveedorId
    ) {
        String provField = proveedorId != null ? String.valueOf(proveedorId) : "null";
        return """
                {
                  "identidad": {
                    "codigo_barras": "%s",
                    "nombre": "%s",
                    "marca_config_id": %d,
                    "categoria_config_id": %d,
                    "unidad_config_id": %d
                  },
                  "finanzas": {
                    "precio_costo": %s,
                    "iva_config_id": %d,
                    "listas_precios": [{"nro_lista": 1, "margen_utilidad": 50.00}]
                  },
                  "logistica": {
                    "stock_actual": %s,
                    "stock_minimo": 2.00,
                    "stock_ideal": 20.00,
                    "ubicacion": "Góndola",
                    "proveedor_id": %s
                  }
                }
                """.formatted(barcode, nombre, marcaId, categoriaBebidasId, unidadUnidadId, costo, iva21Id, stock, provField);
    }

    private String updateProductJson(
            Long version,
            String barcode,
            String nombre,
            Long marcaId,
            String costo,
            String stock,
            Long proveedorId
    ) {
        String provField = proveedorId != null ? String.valueOf(proveedorId) : "null";
        return """
                {
                  "version": %d,
                  "identidad": {
                    "codigo_barras": "%s",
                    "nombre": "%s",
                    "marca_config_id": %d,
                    "categoria_config_id": %d,
                    "unidad_config_id": %d
                  },
                  "finanzas": {
                    "precio_costo": %s,
                    "iva_config_id": %d,
                    "listas_precios": [{"nro_lista": 1, "margen_utilidad": 50.00}]
                  },
                  "logistica": {
                    "stock_actual": %s,
                    "stock_minimo": 2.00,
                    "stock_ideal": 20.00,
                    "ubicacion": "Góndola",
                    "proveedor_id": %s
                  },
                  "motivo_cambio_precio": "TEST"
                }
                """.formatted(version, barcode, nombre, marcaId, categoriaBebidasId, unidadUnidadId, costo, iva21Id, stock, provField);
    }

    private JsonNode readJson(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private static String envOrDefault(String key, String fallback) {
        String val = System.getenv(key);
        return (val != null && !val.isBlank()) ? val : fallback;
    }
}
