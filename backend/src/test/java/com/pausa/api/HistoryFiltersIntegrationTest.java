package com.pausa.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests de integración para el Módulo de Historial en pantalla completa:
 * filtros de ventas, movimientos de caja (+ retiros a caja fuerte), jornadas/turnos,
 * cruce de medianoche por jornadaId y aislamiento multi-kiosco (company_id desde JWT).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@ContextConfiguration(initializers = HistoryFiltersIntegrationTest.IsolatedSchemaInitializer.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class HistoryFiltersIntegrationTest {

    private static final String TEST_SCHEMA = "pausa_history_test";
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

    private String k1Token;
    private String k2Token;

    private Long tipoTurnoMananaId;
    private Long tipoTurnoNocheId;
    private Long metodoEfectivoId;
    private Long metodoTransferenciaId;
    private Long motivoIngresoId;
    private Long motivoEgresoId;
    private Long motivoDevolucionId;
    private Long marcaCocaId;
    private Long categoriaBebidasId;
    private Long unidadUnidadId;
    private Long iva21Id;
    private Long estadoCreditoActivoId;

    private Long k1EmpAnaId;
    private Long k1EmpLuisId;
    private Long k1CustomerId;
    private Long k1ProductId;
    private Long k1Jornada1Id;
    private Long k1Turno1Id;
    private Long k1Turno2Id;
    private Long k1Sale1Id;
    private Long k1Sale2Id;
    private Long k1Sale3Id;
    private Long k1Jornada2Id;

    @BeforeAll
    void setUp() throws Exception {
        String encodedPass = passwordEncoder.encode("test1234");
        jdbc.update(
                "UPDATE usuarios SET password_hash = :hash WHERE LOWER(username) = 'admin'",
                new MapSqlParameterSource("hash", encodedPass)
        );

        Long k2CompanyId = jdbc.queryForObject(
                "INSERT INTO companies (nombre, direccion, activo) VALUES ('Kiosco Hist 2', 'Dir 2', TRUE) RETURNING id",
                new MapSqlParameterSource(),
                Long.class
        );
        jdbc.queryForObject(
                "INSERT INTO usuarios (company_id, nombre, username, email, password_hash, rol, visible) "
                        + "VALUES (:companyId, 'Admin K2', 'admin2', 'admin2@hist.local', :hash, 'ADMIN', TRUE) RETURNING id",
                new MapSqlParameterSource().addValue("companyId", k2CompanyId).addValue("hash", encodedPass),
                Long.class
        );

        k1Token = loginAndGetToken("admin", "test1234");
        k2Token = loginAndGetToken("admin2", "test1234");

        tipoTurnoMananaId = findGlobalConfigId("TIPO_TURNO", "MANANA");
        tipoTurnoNocheId = findGlobalConfigId("TIPO_TURNO", "NOCHE");
        metodoEfectivoId = findGlobalConfigId("METODOS_PAGO", "EFECTIVO");
        metodoTransferenciaId = findGlobalConfigId("METODOS_PAGO", "TRANSFERENCIA");
        motivoIngresoId = findGlobalConfigId("MOTIVO_INGRESO", "INGRESO_CAMBIO");
        motivoEgresoId = findGlobalConfigId("MOTIVO_EGRESO", "GASTOS_LOCAL");
        motivoDevolucionId = findGlobalConfigId("MOTIVO_DEVOLUCION", "ERROR_CARGA");
        marcaCocaId = findGlobalConfigId("MARCAS", "COCA_COLA");
        categoriaBebidasId = findGlobalConfigId("CATEGORIAS", "BEBIDAS");
        unidadUnidadId = findGlobalConfigId("UNIDADES_MEDIDA", "UNIDAD");
        iva21Id = findGlobalConfigId("ALICUOTAS_IVA", "IVA_21");
        estadoCreditoActivoId = findGlobalConfigId("ESTADO_CREDITO", "ACTIVO");

        // Empleados K1
        k1EmpAnaId = createEmployee(k1Token, "Ana Operadora", "CAJERO");
        k1EmpLuisId = createEmployee(k1Token, "Luis Operador", "CAJERO");

        // Cliente y Producto K1
        MvcResult custRes = mockMvc.perform(post("/api/v1/clientes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Maria Gomez","limite_credito":50000,"estado_credito_config_id":%d}
                                """.formatted(estadoCreditoActivoId)))
                .andExpect(status().isCreated())
                .andReturn();
        k1CustomerId = readJson(custRes).get("id").asLong();

        MvcResult prodRes = mockMvc.perform(post("/api/v1/products")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "identidad": {
                                    "codigo_barras": "7795555000001",
                                    "nombre": "Coca Cola 500ml",
                                    "marca_config_id": %d,
                                    "categoria_config_id": %d,
                                    "unidad_config_id": %d
                                  },
                                  "finanzas": {
                                    "precio_costo": 1000.00,
                                    "iva_config_id": %d,
                                    "listas_precios": [{"nro_lista": 1, "margen_utilidad": 50.00}]
                                  },
                                  "logistica": {
                                    "stock_actual": 50.00,
                                    "stock_minimo": 5.00,
                                    "stock_ideal": 20.00,
                                    "ubicacion": "Heladera",
                                    "proveedor_id": null
                                  }
                                }
                                """.formatted(marcaCocaId, categoriaBebidasId, unidadUnidadId, iva21Id)))
                .andExpect(status().isCreated())
                .andReturn();
        k1ProductId = readJson(prodRes).get("id").asLong();

        // Jornada 1: Turno 1 (Ana, antes de medianoche) -> relevo a Turno 2 (Luis, después de medianoche)
        MvcResult j1Res = mockMvc.perform(post("/api/v1/jornadas/iniciar")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipo_turno_config_id":%d,"empleado_id":%d,"fondo_inicial":10000}
                                """.formatted(tipoTurnoMananaId, k1EmpAnaId)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode j1Json = readJson(j1Res);
        k1Jornada1Id = j1Json.get("jornada").get("id").asLong();
        k1Turno1Id = j1Json.get("turno_activo").get("turno_id").asLong();

        // Venta 1 (Turno 1, Ana, Maria Gomez, Efectivo $3000, comp A-001)
        MvcResult s1 = mockMvc.perform(post("/api/v1/ventas")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "cliente_id": %d,
                                  "nro_comprobante": "A-001",
                                  "items": [{"producto_id": %d, "es_rapido": false, "cantidad": 2, "precio_unitario": 1500.00}],
                                  "pagos": [{"metodo_pago_config_id": %d, "monto": 3000.00}]
                                }
                                """.formatted(k1CustomerId, k1ProductId, metodoEfectivoId)))
                .andExpect(status().isCreated())
                .andReturn();
        k1Sale1Id = readJson(s1).get("venta").get("id").asLong();

        // Movimientos Turno 1 (Ana): Ingreso $1000, Egreso $400, Retiro Caja Fuerte $1200
        mockMvc.perform(post("/api/v1/tesoreria/movimientos")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"es_ingreso":true,"monto":1000,"descripcion":"Cambio inicial Ana","destino":"Caja Local","tipo_movimiento_config_id":%d,"referencia_externa":"ING-01"}
                                """.formatted(motivoIngresoId)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/tesoreria/movimientos")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"es_ingreso":false,"monto":400,"descripcion":"Pago flete","destino":"Proveedor","tipo_movimiento_config_id":%d,"referencia_externa":"EGR-01"}
                                """.formatted(motivoEgresoId)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/tesoreria/caja-fuerte/retiro")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"monto":1200,"observaciones":"Sobre medianoche"}
                                """))
                .andExpect(status().isCreated());

        // Relevo a Luis (Turno 2, misma Jornada 1, saldo exacto teórico = 10000+3000+1000-400-1200 = 12400)
        MvcResult handoverRes = mockMvc.perform(post("/api/v1/turnos/relevo")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "saldo_final_real": 12400,
                                  "tipo_turno_config_id": %d,
                                  "empleado_entrante_id": %d,
                                  "migrar_caja": true
                                }
                                """.formatted(tipoTurnoNocheId, k1EmpLuisId)))
                .andExpect(status().isOk())
                .andReturn();
        k1Turno2Id = readJson(handoverRes).get("turno_entrante").get("turno_id").asLong();

        // Venta 2 (Turno 2, Luis, Transferencia $2500, F10)
        MvcResult s2 = mockMvc.perform(post("/api/v1/ventas")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nro_comprobante": "B-002",
                                  "items": [{"descripcion": "Pan casero F10", "es_rapido": true, "cantidad": 1, "precio_unitario": 2500.00}],
                                  "pagos": [{"metodo_pago_config_id": %d, "monto": 2500.00}]
                                }
                                """.formatted(metodoTransferenciaId)))
                .andExpect(status().isCreated())
                .andReturn();
        k1Sale2Id = readJson(s2).get("venta").get("id").asLong();

        // Devolución parcial de Venta 1
        long sale1DetailId = jdbc.queryForObject(
                "SELECT id FROM detalle_ventas WHERE venta_id = :vId LIMIT 1",
                new MapSqlParameterSource("vId", k1Sale1Id),
                Long.class
        );
        mockMvc.perform(post("/api/v1/ventas/" + k1Sale1Id + "/devolucion")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "motivo_devolucion_config_id": %d,
                                  "metodo_reintegro_config_id": %d,
                                  "reintegrar_stock": true,
                                  "items_devueltos": [{"detalle_venta_id": %d, "cantidad": 1, "monto_reintegro": 1500.00}]
                                }
                                """.formatted(motivoDevolucionId, metodoEfectivoId, sale1DetailId)))
                .andExpect(status().isOk());

        // Movimiento Turno 2 (Luis): Egreso $300
        mockMvc.perform(post("/api/v1/tesoreria/movimientos")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"es_ingreso":false,"monto":300,"descripcion":"Articulos limpieza","destino":"Caja Local","tipo_movimiento_config_id":%d}
                                """.formatted(motivoEgresoId)))
                .andExpect(status().isCreated());

        // Cerrar Jornada 1 con diferencia intencional (-100)
        // Teórico T2 = 12400 - 1500 (dev efectivo) - 300 (egreso) = 10600 -> real = 10500
        mockMvc.perform(post("/api/v1/jornadas/terminar")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"saldo_final_real": 10500, "observaciones": "Cierre con diferencia"}
                                """))
                .andExpect(status().isOk());

        // Simular cruce de medianoche en DB para Jornada 1:
        // Turno 1 / Venta 1 / Movimientos T1 -> 2026-12-26 23:45 UTC
        // Turno 2 / Venta 2 / Movimientos T2 -> 2026-12-27 00:30 UTC
        Instant beforeMidnight = Instant.parse("2026-12-26T23:45:00Z");
        Instant afterMidnight = Instant.parse("2026-12-27T00:30:00Z");
        jdbc.update("UPDATE jornadas_comerciales SET fecha_apertura = :ts WHERE id = :id",
                new MapSqlParameterSource().addValue("ts", Timestamp.from(beforeMidnight)).addValue("id", k1Jornada1Id));
        jdbc.update("UPDATE turnos SET fecha_apertura = :ts WHERE id = :id",
                new MapSqlParameterSource().addValue("ts", Timestamp.from(beforeMidnight)).addValue("id", k1Turno1Id));
        jdbc.update("UPDATE turnos SET fecha_apertura = :ts WHERE id = :id",
                new MapSqlParameterSource().addValue("ts", Timestamp.from(afterMidnight)).addValue("id", k1Turno2Id));
        jdbc.update("UPDATE ventas SET fecha = :ts WHERE id = :id",
                new MapSqlParameterSource().addValue("ts", Timestamp.from(beforeMidnight)).addValue("id", k1Sale1Id));
        jdbc.update("UPDATE ventas SET fecha = :ts WHERE id = :id",
                new MapSqlParameterSource().addValue("ts", Timestamp.from(afterMidnight)).addValue("id", k1Sale2Id));
        jdbc.update("UPDATE caja_movimientos SET fecha_movimiento = :ts WHERE caja_sesion_id = (SELECT id FROM caja_sesiones WHERE turno_id = :tId)",
                new MapSqlParameterSource().addValue("ts", Timestamp.from(beforeMidnight)).addValue("tId", k1Turno1Id));
        jdbc.update("UPDATE retiros_caja_fuerte SET fecha_retiro = :ts WHERE caja_sesion_id = (SELECT id FROM caja_sesiones WHERE turno_id = :tId)",
                new MapSqlParameterSource().addValue("ts", Timestamp.from(beforeMidnight)).addValue("tId", k1Turno1Id));
        jdbc.update("UPDATE caja_movimientos SET fecha_movimiento = :ts WHERE caja_sesion_id = (SELECT id FROM caja_sesiones WHERE turno_id = :tId)",
                new MapSqlParameterSource().addValue("ts", Timestamp.from(afterMidnight)).addValue("tId", k1Turno2Id));

        // Iniciar Jornada 2 (ABIERTA, sin diferencia) y registrar Venta 3
        MvcResult j2Res = mockMvc.perform(post("/api/v1/jornadas/iniciar")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipo_turno_config_id":%d,"empleado_id":%d,"fondo_inicial":5000}
                                """.formatted(tipoTurnoMananaId, k1EmpAnaId)))
                .andExpect(status().isCreated())
                .andReturn();
        k1Jornada2Id = readJson(j2Res).get("jornada").get("id").asLong();

        MvcResult s3 = mockMvc.perform(post("/api/v1/ventas")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nro_comprobante": "C-003",
                                  "items": [{"producto_id": %d, "es_rapido": false, "cantidad": 1, "precio_unitario": 1500.00}],
                                  "pagos": [{"metodo_pago_config_id": %d, "monto": 1500.00}]
                                }
                                """.formatted(k1ProductId, metodoEfectivoId)))
                .andExpect(status().isCreated())
                .andReturn();
        k1Sale3Id = readJson(s3).get("venta").get("id").asLong();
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
    void salesFilters_crossMidnightJornadaTurnoDateRangeEmployeeMethodStatusAndSearch() throws Exception {
        // Por jornadaId: incluye Venta 1 (26/12 23:45) y Venta 2 (27/12 00:30), total = 5500
        MvcResult byJornada = mockMvc.perform(get("/api/v1/ventas")
                        .param("soloTurnoActual", "false")
                        .param("jornadaId", String.valueOf(k1Jornada1Id))
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.items[*].id", hasItem(k1Sale1Id.intValue())))
                .andExpect(jsonPath("$.items[*].id", hasItem(k1Sale2Id.intValue())))
                .andReturn();
        assertThat(new BigDecimal(readJson(byJornada).get("totalMonto").asText())).isEqualByComparingTo("5500.00");

        // Por turnoId: solo Venta 2
        mockMvc.perform(get("/api/v1/ventas")
                        .param("soloTurnoActual", "false")
                        .param("turnoId", String.valueOf(k1Turno2Id))
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(k1Sale2Id.intValue()))
                .andExpect(jsonPath("$.items[0].empleado_nombre").value("Luis Operador"))
                .andExpect(jsonPath("$.items[0].tiene_f10").value(true));

        // Por rango de fechas (solo 26/12) -> Venta 1
        mockMvc.perform(get("/api/v1/ventas")
                        .param("soloTurnoActual", "false")
                        .param("desde", "2026-12-26")
                        .param("hasta", "2026-12-26")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(k1Sale1Id.intValue()));

        // Por empleadoId (Luis) -> Venta 2
        mockMvc.perform(get("/api/v1/ventas")
                        .param("soloTurnoActual", "false")
                        .param("empleadoId", String.valueOf(k1EmpLuisId))
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(k1Sale2Id.intValue()));

        // Por medio de pago (Transferencia) -> Venta 2
        mockMvc.perform(get("/api/v1/ventas")
                        .param("soloTurnoActual", "false")
                        .param("metodoPagoId", String.valueOf(metodoTransferenciaId))
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(k1Sale2Id.intValue()));

        // Por q (comprobante, producto, cliente)
        mockMvc.perform(get("/api/v1/ventas")
                        .param("soloTurnoActual", "false")
                        .param("q", "A-001")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(k1Sale1Id.intValue()));

        mockMvc.perform(get("/api/v1/ventas")
                        .param("soloTurnoActual", "false")
                        .param("q", "Maria Gomez")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].cliente_nombre").value("Maria Gomez"));

        mockMvc.perform(get("/api/v1/ventas")
                        .param("soloTurnoActual", "false")
                        .param("q", "Coca Cola")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));

        // Chips conDevolucion y conF10
        mockMvc.perform(get("/api/v1/ventas")
                        .param("soloTurnoActual", "false")
                        .param("conDevolucion", "true")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(k1Sale1Id.intValue()));

        mockMvc.perform(get("/api/v1/ventas")
                        .param("soloTurnoActual", "false")
                        .param("conF10", "true")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(k1Sale2Id.intValue()));

        // Estado CONFIRMADA excluye Venta 1 (DEVUELTA_PARCIAL)
        mockMvc.perform(get("/api/v1/ventas")
                        .param("soloTurnoActual", "false")
                        .param("estado", "CONFIRMADA")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.items[*].id", hasItem(k1Sale2Id.intValue())))
                .andExpect(jsonPath("$.items[*].id", hasItem(k1Sale3Id.intValue())));
    }

    @Test
    @Order(2)
    void treasuryMovementsFilters_crossMidnightSafeBoxTotalsAndSearch() throws Exception {
        // Jornada 1 incluyendo retiros caja fuerte:
        // Ingresos = 1000, Egresos = 400 + 300 + 1200 (retiro) = 1900, Neto = -900
        MvcResult allJ1 = mockMvc.perform(get("/api/v1/tesoreria/movimientos")
                        .param("jornadaId", String.valueOf(k1Jornada1Id))
                        .param("incluirRetiros", "true")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4))
                .andReturn();
        JsonNode allJson = readJson(allJ1);
        assertThat(new BigDecimal(allJson.get("total_ingresos").asText())).isEqualByComparingTo("1000.00");
        assertThat(new BigDecimal(allJson.get("total_egresos").asText())).isEqualByComparingTo("1900.00");
        assertThat(new BigDecimal(allJson.get("total_retiros_caja_fuerte").asText())).isEqualByComparingTo("1200.00");
        assertThat(new BigDecimal(allJson.get("saldo_neto").asText())).isEqualByComparingTo("-900.00");

        // Sin retiros: totalElements = 3, egresos = 700, retiros = 0, neto = 300
        MvcResult noRetiros = mockMvc.perform(get("/api/v1/tesoreria/movimientos")
                        .param("jornadaId", String.valueOf(k1Jornada1Id))
                        .param("incluirRetiros", "false")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andReturn();
        JsonNode noRetJson = readJson(noRetiros);
        assertThat(new BigDecimal(noRetJson.get("total_egresos").asText())).isEqualByComparingTo("700.00");
        assertThat(new BigDecimal(noRetJson.get("total_retiros_caja_fuerte").asText())).isEqualByComparingTo("0.00");
        assertThat(new BigDecimal(noRetJson.get("saldo_neto").asText())).isEqualByComparingTo("300.00");

        // Tipo INGRESO
        mockMvc.perform(get("/api/v1/tesoreria/movimientos")
                        .param("jornadaId", String.valueOf(k1Jornada1Id))
                        .param("tipo", "INGRESO")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].referencia_externa").value("ING-01"));

        // Tipo RETIRO_CAJA_FUERTE
        mockMvc.perform(get("/api/v1/tesoreria/movimientos")
                        .param("jornadaId", String.valueOf(k1Jornada1Id))
                        .param("tipo", "RETIRO_CAJA_FUERTE")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].origen").value("RETIRO_CAJA_FUERTE"));

        // Por destino (CAJA_LOCAL / Caja Local) + empleado Luis
        mockMvc.perform(get("/api/v1/tesoreria/movimientos")
                        .param("destino", "Caja Local")
                        .param("empleadoId", String.valueOf(k1EmpLuisId))
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].descripcion").value("Articulos limpieza"));

        // Por q en descripción/referencia
        mockMvc.perform(get("/api/v1/tesoreria/movimientos")
                        .param("q", "EGR-01")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].descripcion").value("Pago flete"));
    }

    @Test
    @Order(3)
    void businessDaysAndShiftsFilters_estadoEmpleadoSoloConDiferenciaAndSaldoHeredado() throws Exception {
        // Solo con diferencia -> Jornada 1 (-100)
        mockMvc.perform(get("/api/v1/jornadas")
                        .param("soloConDiferencia", "true")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].jornada.id").value(k1Jornada1Id.intValue()));

        // Solo abiertas -> Jornada 2
        mockMvc.perform(get("/api/v1/jornadas")
                        .param("estado", "ABIERTA")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].jornada.id").value(k1Jornada2Id.intValue()));

        // Turnos de Jornada 1 -> Turno 2 tiene saldo_heredado = 12400
        MvcResult tRes = mockMvc.perform(get("/api/v1/turnos/historial")
                        .param("jornadaId", String.valueOf(k1Jornada1Id))
                        .header(HttpHeaders.AUTHORIZATION, bearer(k1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andReturn();
        JsonNode items = readJson(tRes).get("items");
        boolean foundInherited = false;
        for (JsonNode n : items) {
            if (n.get("turno_id").asLong() == k1Turno2Id) {
                assertThat(new BigDecimal(n.get("saldo_heredado").asText())).isEqualByComparingTo("12400.00");
                assertThat(n.get("jornada_id").asLong()).isEqualTo(k1Jornada1Id);
                foundInherited = true;
            }
        }
        assertThat(foundInherited).isTrue();
    }

    @Test
    @Order(4)
    void multiTenantIsolation_kiosco2CannotSeeKiosco1HistoryEvenPassingForeignIds() throws Exception {
        mockMvc.perform(get("/api/v1/ventas")
                        .param("soloTurnoActual", "false")
                        .param("jornadaId", String.valueOf(k1Jornada1Id))
                        .param("turnoId", String.valueOf(k1Turno1Id))
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalMonto").value(0));

        mockMvc.perform(get("/api/v1/tesoreria/movimientos")
                        .param("jornadaId", String.valueOf(k1Jornada1Id))
                        .param("incluirRetiros", "true")
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.total_ingresos").value(0))
                .andExpect(jsonPath("$.total_egresos").value(0))
                .andExpect(jsonPath("$.total_retiros_caja_fuerte").value(0))
                .andExpect(jsonPath("$.saldo_neto").value(0));

        mockMvc.perform(get("/api/v1/jornadas")
                        .param("jornadaId", String.valueOf(k1Jornada1Id))
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/v1/turnos/historial")
                        .param("jornadaId", String.valueOf(k1Jornada1Id))
                        .header(HttpHeaders.AUTHORIZATION, bearer(k2Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    private Long createEmployee(String token, String nombre, String rol) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/empleados")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"%s","rol_operativo":"%s"}
                                """.formatted(nombre, rol)))
                .andExpect(status().isCreated())
                .andReturn();
        return readJson(res).get("id").asLong();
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
                JOIN configuracion_cabecera cc ON cc.id = cd.config_header_id
                WHERE cc.code = :headerCode
                  AND cd.code = :detailCode
                  AND cd.company_id IS NULL
                """,
                new MapSqlParameterSource().addValue("headerCode", headerCode).addValue("detailCode", detailCode),
                Long.class);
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
