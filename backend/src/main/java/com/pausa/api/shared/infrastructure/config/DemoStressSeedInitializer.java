package com.pausa.api.shared.infrastructure.config;

import com.pausa.api.treasury.domain.port.out.ExternalCashFlowsPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * Seeder de estrés y demo realista aislado estrictamente bajo @Profile("demo").
 * Nunca se ejecuta en producción ni en tests unitarios/integración (mvn test).
 *
 * Variables de entorno:
 *   DEMO_SEED_WITH_IMAGES=false|true (default: false)
 *   DEMO_SEED_RESET=false|true       (default: false)
 *   ADMIN_DEV_PASSWORD=admin123      (default: admin123)
 */
@Component
@Profile("demo")
@Order(10)
public class DemoStressSeedInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoStressSeedInitializer.class);

    private static final String PLACEHOLDER_HASH = "$2a$10$REEMPLAZAR_CON_HASH_BCRYPT_REAL";
    private static final String KIOSCO1_NAME = "PAUSA Kiosco Central";
    private static final String KIOSCO2_NAME = "PAUSA Kiosco 2";
    private static final ZoneId AR_ZONE = ZoneId.of("America/Argentina/Buenos_Aires");
    private static final String DEMO_BARCODE_PREFIX = "779880";

    public static final String IMG_URL_1 =
            "https://i.pinimg.com/736x/3c/03/f5/3c03f5a82e27e015fb0b572410651708.jpg";
    public static final String IMG_URL_2 =
            "https://masonlineprod.vtexassets.com/arquivos/ids/348873-800-auto?v=638772378469230000&width=800&height=auto&aspect=true";
    public static final String IMG_URL_3 =
            "https://thefoodmarketar.vtexassets.com/arquivos/ids/160630-1200-auto?v=638167556275930000&width=1200&height=auto&aspect=true";

    private static final BigDecimal SCALE_UNIT = BigDecimal.ONE.setScale(4, RoundingMode.HALF_UP);
    private static final BigDecimal ZERO4 = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);

    private final NamedParameterJdbcTemplate namedJdbc;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate txTemplate;
    private final PasswordEncoder passwordEncoder;
    private final ExternalCashFlowsPort externalCashFlowsPort;
    private final boolean withImages;
    private final boolean reset;
    private final String adminPassword;

    public DemoStressSeedInitializer(
            NamedParameterJdbcTemplate namedJdbc,
            TransactionTemplate txTemplate,
            PasswordEncoder passwordEncoder,
            ExternalCashFlowsPort externalCashFlowsPort,
            @Value("${pausa.demo-seed.with-images:false}") boolean withImages,
            @Value("${pausa.demo-seed.reset:false}") boolean reset,
            @Value("${ADMIN_DEV_PASSWORD:admin123}") String adminPassword
    ) {
        this.namedJdbc = namedJdbc;
        this.jdbc = namedJdbc.getJdbcTemplate();
        this.txTemplate = txTemplate;
        this.passwordEncoder = passwordEncoder;
        this.externalCashFlowsPort = externalCashFlowsPort;
        this.withImages = withImages;
        this.reset = reset;
        this.adminPassword = adminPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        long startMs = System.currentTimeMillis();
        log.info("DemoStressSeedInitializer: iniciando (withImages={}, reset={})...", withImages, reset);

        txTemplate.executeWithoutResult(status -> seedAll());

        long elapsedMs = System.currentTimeMillis() - startMs;
        log.info("DemoStressSeedInitializer: finalizado en {} ms.", elapsedMs);
    }

    private void seedAll() {
        String adminHash = passwordEncoder.encode(adminPassword);
        String pin1234Hash = passwordEncoder.encode("1234");
        String pin4321Hash = passwordEncoder.encode("4321");

        // 1. Asegurar sucursales y usuarios administradores
        KioskContext k1Ctx = ensureCompanyAndAdmin(
                KIOSCO1_NAME, "30-71500001-3", "Av. Rivadavia 4820, CABA", "11-4500-1001",
                "admin", "admin@pausa.local", "Administrador", adminHash, 800
        );
        KioskContext k2Ctx = ensureCompanyAndAdmin(
                KIOSCO2_NAME, "30-71654321-9", "Av. Corrientes 2450, CABA", "11-4500-2002",
                "admin2", "admin2@pausa.local", "Administrador Kiosco 2", adminHash, 400
        );

        // 2. Idempotencia
        Integer existingDemoElems = jdbc.queryForObject(
                "SELECT COUNT(*) FROM elementos WHERE codigo_barras LIKE ?",
                Integer.class,
                DEMO_BARCODE_PREFIX + "%"
        );
        if (existingDemoElems != null && existingDemoElems >= 300 && !reset) {
            applyImagesFlag(withImages);
            logSummary("Dataset demo ya existente (idempotente), solo se sincronizó flag imagen_url");
            return;
        }

        // 3. Reset opcional (o cierre defensivo de jornadas/turnos previos si se siembra sobre dev sucia)
        if (reset) {
            log.warn("DemoStressSeedInitializer: DEMO_SEED_RESET=true -> limpiando datos transaccionales y catálogos demo...");
            wipeDemoData();
        } else {
            closeStaleOpenOperations();
        }

        // 4. Enriquecer catálogos globales V2/V3 sin romper constraints parciales
        enrichGlobalConfigs();
        ConfigCache cfg = loadConfigCache();

        Random rng = new Random(20261228L);

        // 5. Empleados, Proveedores y Clientes por kiosco
        List<Long> k1Employees = seedEmployees(k1Ctx.companyId(), List.of(
                new EmpSpec("Administrador", "ADMIN", pin1234Hash),
                new EmpSpec("Sofía Martínez", "ENCARGADO", pin4321Hash),
                new EmpSpec("Lucas Fernández", "CAJERO", pin1234Hash),
                new EmpSpec("Camila Rojas", "CAJERO", null)
        ));
        List<Long> k2Employees = seedEmployees(k2Ctx.companyId(), List.of(
                new EmpSpec("Administrador Kiosco 2", "ADMIN", pin1234Hash),
                new EmpSpec("Martín Gómez", "ENCARGADO", pin4321Hash),
                new EmpSpec("Valentina López", "CAJERO", null)
        ));

        List<Long> k1Suppliers = seedSuppliers(k1Ctx.companyId(), "K1", "549114500100", List.of(
                "Distribuidora Norte Bebidas", "Arcor Mayorista Sur", "Tabacalera del Centro",
                "Snacks & Golosinas Express", "Lácteos La Serenísima Dist.", "Almacén Mayorista Rivadavia"
        ));
        List<Long> k2Suppliers = seedSuppliers(k2Ctx.companyId(), "K2", "549114600200", List.of(
                "Bebidas Corrientes SRL", "Golosinas Once Dist.", "Distribuidora Tabaco BA",
                "Mayorista Snacks Palermo", "Distribuidora Láctea Oeste", "Almacén Integral Balvanera"
        ));

        ClientSeed k1Clients = seedClients(k1Ctx.companyId(), cfg, rng, "549115100", 1);
        ClientSeed k2Clients = seedClients(k2Ctx.companyId(), cfg, rng, "549115200", 2);

        // 6. Catálogo maestro (150 compartidos + 150 excl K1 + 150 excl K2 + 20 genéricos c/u = 320 prod/kiosco)
        List<ProductDef> sharedDefs = buildSharedCatalog(150);
        List<ProductDef> k1ExclusiveDefs = buildExclusiveCatalog("K1", "7798802", 150);
        List<ProductDef> k2ExclusiveDefs = buildExclusiveCatalog("K2", "7798803", 150);
        List<ProductDef> k1GenericDefs = buildGenericCatalog(k1Ctx.companyId());
        List<ProductDef> k2GenericDefs = buildGenericCatalog(k2Ctx.companyId());

        List<Long> sharedElementIds = insertElements(sharedDefs, cfg);
        List<Long> k1ExclusiveElementIds = insertElements(k1ExclusiveDefs, cfg);
        List<Long> k2ExclusiveElementIds = insertElements(k2ExclusiveDefs, cfg);
        List<Long> k1GenericElementIds = insertElements(k1GenericDefs, cfg);
        List<Long> k2GenericElementIds = insertElements(k2GenericDefs, cfg);

        List<ProductRecord> k1Products = seedKioskProducts(
                k1Ctx.companyId(), k1Ctx.userId(),
                sharedElementIds, sharedDefs,
                k1ExclusiveElementIds, k1ExclusiveDefs,
                k1GenericElementIds, k1GenericDefs,
                k1Suppliers, cfg, rng
        );
        List<ProductRecord> k2Products = seedKioskProducts(
                k2Ctx.companyId(), k2Ctx.userId(),
                sharedElementIds, sharedDefs,
                k2ExclusiveElementIds, k2ExclusiveDefs,
                k2GenericElementIds, k2GenericDefs,
                k2Suppliers, cfg, rng
        );

        // Aplicar imágenes según DEMO_SEED_WITH_IMAGES
        applyImagesFlag(withImages);

        // 7. Jornadas (30 días), Turnos, Caja, Ventas, F10, Devoluciones, Fiados, Tesorería y Caja Fuerte
        seedOperationalHistory(k1Ctx, k1Employees, k1Clients, k1Products, cfg, rng, 1);
        seedOperationalHistory(k2Ctx, k2Employees, k2Clients, k2Products, cfg, rng, 2);

        logSummary("Seed demo completado exitosamente");
    }

    private KioskContext ensureCompanyAndAdmin(
            String companyName, String cuit, String direccion, String telefono,
            String username, String email, String operatorName, String adminHash, int targetSales
    ) {
        List<Long> companies = namedJdbc.queryForList(
                "SELECT id FROM companies WHERE nombre = :nombre ORDER BY id ASC LIMIT 1",
                new MapSqlParameterSource("nombre", companyName),
                Long.class
        );
        Long companyId;
        if (companies.isEmpty()) {
            companyId = namedJdbc.queryForObject(
                    "INSERT INTO companies (nombre, cuit, direccion, telefono, activo) "
                            + "VALUES (:nombre, :cuit, :direccion, :telefono, TRUE) RETURNING id",
                    new MapSqlParameterSource()
                            .addValue("nombre", companyName)
                            .addValue("cuit", cuit)
                            .addValue("direccion", direccion)
                            .addValue("telefono", telefono),
                    Long.class
            );
        } else {
            companyId = companies.get(0);
        }

        List<Map<String, Object>> users = namedJdbc.queryForList(
                "SELECT id, password_hash FROM usuarios WHERE LOWER(username) = :u LIMIT 1",
                new MapSqlParameterSource("u", username.toLowerCase(Locale.ROOT))
        );
        Long userId;
        if (users.isEmpty()) {
            userId = namedJdbc.queryForObject(
                    "INSERT INTO usuarios (company_id, nombre, username, email, password_hash, rol, visible) "
                            + "VALUES (:companyId, :nombre, :username, :email, :hash, 'ADMIN', TRUE) RETURNING id",
                    new MapSqlParameterSource()
                            .addValue("companyId", companyId)
                            .addValue("nombre", operatorName)
                            .addValue("username", username)
                            .addValue("email", email)
                            .addValue("hash", adminHash),
                    Long.class
            );
        } else {
            userId = ((Number) users.get(0).get("id")).longValue();
            String currentHash = (String) users.get(0).get("password_hash");
            if (currentHash == null || PLACEHOLDER_HASH.equals(currentHash)) {
                jdbc.update("UPDATE usuarios SET password_hash = ? WHERE id = ?", adminHash, userId);
            }
        }
        return new KioskContext(companyId, userId, companyName, targetSales);
    }

    private void wipeDemoData() {
        String[] tablesInOrder = {
                "devoluciones_venta_detalle",
                "devoluciones_venta",
                "ventas_rapidas_imputaciones",
                "ventas_rapidas_pendientes",
                "pagos_venta",
                "detalle_ventas",
                "cuenta_corriente_movimientos",
                "ventas",
                "retiros_caja_fuerte",
                "caja_movimientos",
                "caja_sesiones",
                "turnos",
                "jornadas_comerciales",
                "historico_precios",
                "productos_precios",
                "productos",
                "elementos",
                "clientes",
                "proveedores",
                "empleados"
        };
        for (String table : tablesInOrder) {
            jdbc.execute("DELETE FROM " + table);
        }
    }

    private void closeStaleOpenOperations() {
        jdbc.update("""
                UPDATE caja_sesiones
                SET estado = 'CERRADA',
                    fecha_cierre = COALESCE(fecha_cierre, CURRENT_TIMESTAMP),
                    saldo_final_teorico = COALESCE(saldo_final_teorico, saldo_inicial),
                    saldo_final_real = COALESCE(saldo_final_real, saldo_inicial),
                    diferencia = COALESCE(diferencia, 0)
                WHERE estado = 'ABIERTA'
                """);
        jdbc.update("""
                UPDATE turnos
                SET estado = 'CERRADO',
                    fecha_cierre = COALESCE(fecha_cierre, CURRENT_TIMESTAMP)
                WHERE estado = 'ABIERTO'
                """);
        jdbc.update("""
                UPDATE jornadas_comerciales
                SET estado = 'CERRADA',
                    fecha_cierre = COALESCE(fecha_cierre, CURRENT_TIMESTAMP),
                    saldo_final_consolidado = COALESCE(saldo_final_consolidado, fondo_inicial)
                WHERE estado = 'ABIERTA'
                """);
    }

    private void applyImagesFlag(boolean enableImages) {
        if (!enableImages) {
            int updated = jdbc.update("UPDATE elementos SET imagen_url = NULL WHERE imagen_url IS NOT NULL");
            log.info("DemoStressSeedInitializer: imágenes desactivadas (DEMO_SEED_WITH_IMAGES=false, limpiadas={})", updated);
            return;
        }
        String sql = """
                WITH ranked AS (
                    SELECT id, ROW_NUMBER() OVER (ORDER BY id) AS rn
                    FROM elementos
                )
                UPDATE elementos e
                SET imagen_url = CASE
                    WHEN (r.rn % 10) = 0 THEN NULL
                    WHEN (r.rn % 3) = 0 THEN ?
                    WHEN (r.rn % 3) = 1 THEN ?
                    ELSE ?
                END
                FROM ranked r
                WHERE e.id = r.id
                """;
        int updated = jdbc.update(sql, IMG_URL_1, IMG_URL_2, IMG_URL_3);
        log.info("DemoStressSeedInitializer: imágenes activadas (DEMO_SEED_WITH_IMAGES=true, actualizadas={})", updated);
    }

    private void enrichGlobalConfigs() {
        insertGlobalConfig("CATEGORIAS", "SNACKS", "Snacks", "{\"iva_default\": 21, \"utilidad_sugerida\": 48.0}");
        insertGlobalConfig("CATEGORIAS", "LACTEOS", "Lácteos", "{\"iva_default\": 21, \"utilidad_sugerida\": 30.0}");
        insertGlobalConfig("CATEGORIAS", "KIOSCO", "Kiosco", "{\"iva_default\": 21, \"utilidad_sugerida\": 45.0}");

        String[][] brands = {
                {"PEPSI", "Pepsi"},
                {"QUILMES", "Quilmes"},
                {"LAYS", "Lay's"},
                {"BAGLEY", "Bagley"},
                {"TERRABUSI", "Terrabusi"},
                {"MARLBORO", "Marlboro"},
                {"PHILIP_MORRIS", "Philip Morris"},
                {"LA_SERENISIMA", "La Serenísima"},
                {"MILKA", "Milka"},
                {"JORGITO", "Jorgito"},
                {"GUAYMALLEN", "Guaymallén"},
                {"DORITOS", "Doritos"},
                {"VILLAVICENCIO", "Villavicencio"},
                {"SPEED", "Speed"},
                {"FANTA", "Fanta"},
                {"SPRITE", "Sprite"}
        };
        for (String[] b : brands) {
            insertGlobalConfig("MARCAS", b[0], b[1], "{}");
        }

        insertGlobalConfig("MOTIVO_INGRESO", "CAMBIO_BANCO", "Cambio de Banco", "{}");
        insertGlobalConfig("MOTIVO_INGRESO", "FONDO_EXTRA", "Refuerzo de Cambio", "{}");
        insertGlobalConfig("MOTIVO_EGRESO", "INSUMOS_LOCAL", "Insumos y Limpieza", "{}");
        insertGlobalConfig("MOTIVO_EGRESO", "ADELANTO_EMPLEADO", "Adelanto a Empleado", "{}");
        insertGlobalConfig("MOTIVO_DEVOLUCION", "ERROR_COBRO", "Error de Cobro", "{}");
    }

    private void insertGlobalConfig(String headerCode, String code, String name, String attributeJson) {
        jdbc.update("""
                INSERT INTO configuracion_detalle (config_header_id, company_id, name, code, system_parameter, attribute, visible)
                VALUES (
                    (SELECT id FROM configuracion_cabecera WHERE code = ?),
                    NULL, ?, ?, FALSE, CAST(? AS jsonb), TRUE
                )
                ON CONFLICT (config_header_id, code) WHERE company_id IS NULL DO NOTHING
                """, headerCode, name, code, attributeJson);
    }

    private ConfigCache loadConfigCache() {
        List<String> needed = List.of(
                "CATEGORIAS", "MARCAS", "UNIDADES_MEDIDA", "ALICUOTAS_IVA",
                "METODOS_PAGO", "MOTIVO_INGRESO", "MOTIVO_EGRESO", "MOTIVO_DEVOLUCION",
                "TIPO_TURNO", "TIPO_CLIENTE", "ESTADO_CREDITO", "UBICACIONES", "DESTINOS_CAJA"
        );
        Map<String, Map<String, Long>> byHeader = new HashMap<>();
        namedJdbc.query(
                """
                        SELECT ch.code AS hcode, cd.code AS dcode, cd.id
                        FROM configuracion_detalle cd
                        JOIN configuracion_cabecera ch ON ch.id = cd.config_header_id
                        WHERE cd.company_id IS NULL
                          AND cd.visible = TRUE
                          AND ch.code IN (:headers)
                        """,
                new MapSqlParameterSource("headers", needed),
                rs -> {
                    byHeader.computeIfAbsent(rs.getString("hcode"), k -> new LinkedHashMap<>())
                            .put(rs.getString("dcode"), rs.getLong("id"));
                }
        );
        return new ConfigCache(byHeader);
    }

    private List<Long> seedEmployees(Long companyId, List<EmpSpec> specs) {
        List<Long> ids = new ArrayList<>();
        for (EmpSpec s : specs) {
            List<Long> existing = jdbc.queryForList(
                    "SELECT id FROM empleados WHERE company_id = ? AND LOWER(TRIM(nombre)) = LOWER(TRIM(?)) AND visible = TRUE LIMIT 1",
                    Long.class,
                    companyId, s.nombre()
            );
            if (!existing.isEmpty()) {
                Long id = existing.get(0);
                jdbc.update(
                        "UPDATE empleados SET rol_operativo = ?, pin_rapido_hash = ? WHERE id = ?",
                        s.rolOperativo(), s.pinHash(), id
                );
                ids.add(id);
            } else {
                Long id = jdbc.queryForObject(
                        "INSERT INTO empleados (company_id, nombre, rol_operativo, pin_rapido_hash, visible) "
                                + "VALUES (?, ?, ?, ?, TRUE) RETURNING id",
                        Long.class,
                        companyId, s.nombre(), s.rolOperativo(), s.pinHash()
                );
                ids.add(id);
            }
        }
        return ids;
    }

    private List<Long> seedSuppliers(Long companyId, String tag, String phonePrefix, List<String> names) {
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < names.size(); i++) {
            String name = names.get(i);
            String phone = phonePrefix + (i + 1);
            String cuit = String.format("30-71%d%04d-%d", companyId % 9 + 1, 1000 + i * 37, (i + 2) % 9);
            String email = String.format("pedidos%d.%s@proveedor.local", i + 1, tag.toLowerCase(Locale.ROOT));
            String notes = "Pedidos por WhatsApp - Entrega lunes y jueves";
            Long id = jdbc.queryForObject(
                    "INSERT INTO proveedores (company_id, nombre, telefono, cuit, email, notas, visible) "
                            + "VALUES (?, ?, ?, ?, ?, ?, TRUE) RETURNING id",
                    Long.class,
                    companyId, name, phone, cuit, email, notes
            );
            ids.add(id);
        }
        return ids;
    }

    private ClientSeed seedClients(Long companyId, ConfigCache cfg, Random rng, String phonePrefix, int kioskNum) {
        String[] names = {
                "Juan Pérez", "María González", "Carlos Rodríguez", "Ana Fernández",
                "Diego López", "Laura Martínez", "Federico Gómez", "Lucía Díaz",
                "Matías Sánchez", "Sofía Romero", "Tomás Herrera", "Florencia Torres",
                "Nicolás Ruiz", "Carolina Flores", "Agustín Acosta", "Juliana Medina",
                "Sebastián Castro", "Micaela Ortega"
        };
        Long estadoActivo = cfg.id("ESTADO_CREDITO", "ACTIVO");
        Long estadoSuspendido = cfg.id("ESTADO_CREDITO", "SUSPENDIDO");
        Long[] tipos = {
                cfg.id("TIPO_CLIENTE", "VECINO"),
                cfg.id("TIPO_CLIENTE", "VECINO"),
                cfg.id("TIPO_CLIENTE", "EMPLEADO"),
                cfg.id("TIPO_CLIENTE", "MAYORISTA")
        };

        List<Long> upToDate = new ArrayList<>();
        List<Long> debtors = new ArrayList<>();
        List<Long> suspended = new ArrayList<>();

        for (int i = 0; i < names.length; i++) {
            String nombre = names[i] + (kioskNum == 2 ? " (Suc.2)" : "");
            String tel = phonePrefix + String.format("%04d", 1000 + i);
            Long tipo = tipos[i % tipos.length];
            boolean isSuspended = i >= 16;
            Long estado = isSuspended ? estadoSuspendido : estadoActivo;
            BigDecimal limite = BigDecimal.valueOf((50 + rng.nextInt(8) * 10) * 1000L).setScale(4, RoundingMode.HALF_UP);

            Long id = jdbc.queryForObject(
                    """
                            INSERT INTO clientes (company_id, nombre, telefono, tipo_cliente_config_id,
                                                  estado_credito_config_id, limite_credito, saldo_actual, visible)
                            VALUES (?, ?, ?, ?, ?, ?, 0, TRUE) RETURNING id
                            """,
                    Long.class,
                    companyId, nombre, tel, tipo, estado, limite
            );
            if (i < 6) {
                upToDate.add(id);
            } else if (i < 16) {
                debtors.add(id);
            } else {
                suspended.add(id);
            }
        }
        return new ClientSeed(upToDate, debtors, suspended);
    }

    private List<ProductDef> buildSharedCatalog(int targetCount) {
        List<ProductDef> list = new ArrayList<>();
        // Variantes repetidas para probar búsqueda multi-token y grilla
        String[][] curated = {
                {"Coca-Cola Original Lata 354ml", "COCA_COLA", "BEBIDAS", "650"},
                {"Coca-Cola Original Botella 500ml", "COCA_COLA", "BEBIDAS", "950"},
                {"Coca-Cola Original Botella 1.5L", "COCA_COLA", "BEBIDAS", "1950"},
                {"Coca-Cola Original Botella 2.25L", "COCA_COLA", "BEBIDAS", "2550"},
                {"Coca-Cola Sin Azúcar Lata 354ml", "COCA_COLA", "BEBIDAS", "650"},
                {"Coca-Cola Sin Azúcar Botella 500ml", "COCA_COLA", "BEBIDAS", "950"},
                {"Coca-Cola Sin Azúcar Botella 1.5L", "COCA_COLA", "BEBIDAS", "1950"},
                {"Coca-Cola Light Botella 500ml", "COCA_COLA", "BEBIDAS", "950"},
                {"Sprite Lima Limón 500ml", "SPRITE", "BEBIDAS", "900"},
                {"Sprite Lima Limón 1.5L", "SPRITE", "BEBIDAS", "1850"},
                {"Sprite Sin Azúcar 500ml", "SPRITE", "BEBIDAS", "900"},
                {"Fanta Naranja 500ml", "FANTA", "BEBIDAS", "900"},
                {"Fanta Naranja 1.5L", "FANTA", "BEBIDAS", "1850"},
                {"Fanta Pomelo 500ml", "FANTA", "BEBIDAS", "900"},
                {"Pepsi Regular 500ml", "PEPSI", "BEBIDAS", "850"},
                {"Pepsi Black 500ml", "PEPSI", "BEBIDAS", "850"},
                {"Pepsi Regular 1.5L", "PEPSI", "BEBIDAS", "1750"},
                {"Pepsi Lata 354ml", "PEPSI", "BEBIDAS", "600"},
                {"Quilmes Clásica Lata 473ml", "QUILMES", "BEBIDAS", "1200"},
                {"Quilmes Sin Alcohol Lata 473ml", "QUILMES", "BEBIDAS", "1150"},
                {"Quilmes Bajo Cero Lata 473ml", "QUILMES", "BEBIDAS", "1200"},
                {"Quilmes Stout Lata 473ml", "QUILMES", "BEBIDAS", "1300"},
                {"Villavicencio Agua Sin Gas 500ml", "VILLAVICENCIO", "BEBIDAS", "550"},
                {"Villavicencio Agua Sin Gas 1.5L", "VILLAVICENCIO", "BEBIDAS", "1050"},
                {"Villavicencio Agua Con Gas 500ml", "VILLAVICENCIO", "BEBIDAS", "550"},
                {"Speed Unlimited Lata 250ml", "SPEED", "BEBIDAS", "950"},
                {"Speed Unlimited XL 473ml", "SPEED", "BEBIDAS", "1450"},
                {"Doritos Queso 77g", "DORITOS", "SNACKS", "1150"},
                {"Doritos Queso Picante 77g", "DORITOS", "SNACKS", "1150"},
                {"Doritos Dippas Original 77g", "DORITOS", "SNACKS", "1150"},
                {"Doritos Queso 140g", "DORITOS", "SNACKS", "2050"},
                {"Doritos Flamin Hot 77g", "DORITOS", "SNACKS", "1200"},
                {"Lay's Clásicas 85g", "LAYS", "SNACKS", "1100"},
                {"Lay's Jamón Serrano 85g", "LAYS", "SNACKS", "1150"},
                {"Lay's Queso Crema y Cebolla 85g", "LAYS", "SNACKS", "1150"},
                {"Lay's Clásicas 140g", "LAYS", "SNACKS", "1950"},
                {"Lay's Corte Americano 85g", "LAYS", "SNACKS", "1150"},
                {"Alfajor Jorgito Chocolate", "JORGITO", "GOLOSINAS", "550"},
                {"Alfajor Jorgito Dulce de Leche", "JORGITO", "GOLOSINAS", "550"},
                {"Alfajor Jorgito Blanco", "JORGITO", "GOLOSINAS", "550"},
                {"Alfajor Jorgito Fruta", "JORGITO", "GOLOSINAS", "500"},
                {"Alfajor Guaymallén Chocolate", "GUAYMALLEN", "GOLOSINAS", "300"},
                {"Alfajor Guaymallén Blanco", "GUAYMALLEN", "GOLOSINAS", "300"},
                {"Alfajor Guaymallén Oro", "GUAYMALLEN", "GOLOSINAS", "400"},
                {"Alfajor Guaymallén Membrillo", "GUAYMALLEN", "GOLOSINAS", "300"},
                {"Alfajor Milka Mousse", "MILKA", "GOLOSINAS", "850"},
                {"Alfajor Milka Dulce de Leche Triple", "MILKA", "GOLOSINAS", "1050"},
                {"Alfajor Milka Oreo", "MILKA", "GOLOSINAS", "1050"},
                {"Alfajor Terrabusi Clásico", "TERRABUSI", "GOLOSINAS", "600"},
                {"Alfajor Terrabusi Triple Torta", "TERRABUSI", "GOLOSINAS", "950"},
                {"Chocolate Milka Leche 100g", "MILKA", "GOLOSINAS", "1850"},
                {"Chocolate Milka Almendras 100g", "MILKA", "GOLOSINAS", "1950"},
                {"Chocolate Milka Oreo 100g", "MILKA", "GOLOSINAS", "1950"},
                {"Chocolate Cofler Block 38g", "ARCOR", "GOLOSINAS", "650"},
                {"Chocolate Cofler Block 110g", "ARCOR", "GOLOSINAS", "1750"},
                {"Rocklets Clásicos 40g", "ARCOR", "GOLOSINAS", "550"},
                {"Bon o Bon Clásico", "ARCOR", "GOLOSINAS", "300"},
                {"Bon o Bon Blanco", "ARCOR", "GOLOSINAS", "300"},
                {"Turrón Arcor 25g", "ARCOR", "GOLOSINAS", "220"},
                {"Chicle Topline Menta", "ARCOR", "GOLOSINAS", "380"},
                {"Chicle Topline Sandía", "ARCOR", "GOLOSINAS", "380"},
                {"Chicle Topline Frutilla", "ARCOR", "GOLOSINAS", "380"},
                {"Caramelos Sugus Confites 50g", "ARCOR", "GOLOSINAS", "450"},
                {"Galletitas Rumba 112g", "BAGLEY", "ALMACEN", "750"},
                {"Galletitas Mellizas 112g", "BAGLEY", "ALMACEN", "750"},
                {"Galletitas Chocolinas 170g", "BAGLEY", "ALMACEN", "950"},
                {"Galletitas Chocolinas 250g", "BAGLEY", "ALMACEN", "1350"},
                {"Galletitas Opera 55g", "BAGLEY", "ALMACEN", "450"},
                {"Galletitas Sonrisas 118g", "BAGLEY", "ALMACEN", "800"},
                {"Galletitas Variedad 300g", "TERRABUSI", "ALMACEN", "1450"},
                {"Galletitas Pepitos 119g", "TERRABUSI", "ALMACEN", "950"},
                {"Galletitas Melba 120g", "TERRABUSI", "ALMACEN", "900"},
                {"Marlboro Red Box 20", "MARLBORO", "CIGARRILLOS", "3100"},
                {"Marlboro Red KS 20", "MARLBORO", "CIGARRILLOS", "2850"},
                {"Marlboro Gold Box 20", "MARLBORO", "CIGARRILLOS", "3100"},
                {"Marlboro Crafted Red 20", "MARLBORO", "CIGARRILLOS", "2450"},
                {"Marlboro Ice Blast 20", "MARLBORO", "CIGARRILLOS", "3150"},
                {"Philip Morris Box 20", "PHILIP_MORRIS", "CIGARRILLOS", "2700"},
                {"Philip Morris Blue Spin 20", "PHILIP_MORRIS", "CIGARRILLOS", "2750"},
                {"Philip Morris KS 10", "PHILIP_MORRIS", "CIGARRILLOS", "1450"},
                {"Leche La Serenísima Entera 1L", "LA_SERENISIMA", "LACTEOS", "1150"},
                {"Leche La Serenísima Descremada 1L", "LA_SERENISIMA", "LACTEOS", "1150"},
                {"Chocolatada Cindor 200ml", "LA_SERENISIMA", "LACTEOS", "700"},
                {"Chocolatada Cindor 1L", "LA_SERENISIMA", "LACTEOS", "2250"},
                {"Yogur Bebible Frutilla 190g", "LA_SERENISIMA", "LACTEOS", "750"},
                {"Yogur Bebible Vainilla 190g", "LA_SERENISIMA", "LACTEOS", "750"},
                {"Postre Serenito Chocolate 100g", "LA_SERENISIMA", "LACTEOS", "700"},
                {"Manteca La Serenísima 100g", "LA_SERENISIMA", "LACTEOS", "1250"},
                {"Encendedor BIC Chico", "GENERICA", "KIOSCO", "850"},
                {"Encendedor BIC Grande", "GENERICA", "KIOSCO", "1150"}
        };

        int idx = 1;
        for (String[] c : curated) {
            String ean = String.format("7798801%06d", idx++);
            list.add(new ProductDef(ean, c[0], c[1], c[2], "UNIDAD", new BigDecimal(c[3])));
        }

        String[] extraTemplates = {
                "Gomitas Frutales %dg", "Maní Salado %dg", "Papas Fritas %dg", "Palitos Salados %dg",
                "Agua Saborizada Naranja %dml", "Agua Saborizada Pomelo %dml", "Jugo en Caja Manzana %dml",
                "Galletitas Agua %dg", "Galletitas Dulces Vainilla %dg", "Barrita de Cereal %dg",
                "Pastillas Menta %dg", "Chupetín Frutal %dg", "Pañuelos Descartables Pack %d",
                "Pilas Alcalinas AA x%d", "Toallitas Húmedas x%d"
        };
        String[] extraBrands = {"ARCOR", "LAYS", "BAGLEY", "TERRABUSI", "VILLAVICENCIO", "GENERICA", "MILKA"};
        String[] extraCats = {"GOLOSINAS", "SNACKS", "BEBIDAS", "ALMACEN", "KIOSCO", "LACTEOS"};
        int[] sizes = {40, 50, 75, 100, 120, 150, 200, 250, 500};

        while (list.size() < targetCount) {
            int n = list.size();
            String ean = String.format("7798801%06d", idx++);
            String tpl = extraTemplates[n % extraTemplates.length];
            int sz = sizes[n % sizes.length];
            String name = String.format(tpl, sz) + " Ed." + ((n / extraTemplates.length) + 1);
            String brand = extraBrands[n % extraBrands.length];
            String cat = extraCats[n % extraCats.length];
            BigDecimal baseCost = BigDecimal.valueOf(250 + ((n * 73) % 1600));
            list.add(new ProductDef(ean, name, brand, cat, "UNIDAD", baseCost));
        }
        return list;
    }

    private List<ProductDef> buildExclusiveCatalog(String tag, String eanPrefix7, int count) {
        String[] cats = {"BEBIDAS", "GOLOSINAS", "SNACKS", "CIGARRILLOS", "ALMACEN", "LACTEOS", "KIOSCO"};
        String[] brands = {
                "COCA_COLA", "PEPSI", "QUILMES", "LAYS", "DORITOS", "BAGLEY", "TERRABUSI",
                "ARCOR", "MILKA", "JORGITO", "GUAYMALLEN", "LA_SERENISIMA", "MARLBORO",
                "PHILIP_MORRIS", "VILLAVICENCIO", "SPEED", "FANTA", "SPRITE", "GENERICA"
        };
        String[] bases = {
                "Combo Bebida Fría", "Snack Crocante Queso", "Galletita Rellena", "Chocolate con Leche",
                "Caramelos Ácidos", "Bebida Isotónica", "Agua Mineral Gas", "Yerba Mate Suave",
                "Café Instantáneo", "Té en Saquitos", "Mermelada Frutilla", "Dulce de Leche",
                "Yogur con Cereales", "Queso Untable", "Tabaco Armar", "Filtro Slim",
                "Papel Seda", "Alcohol en Gel", "Curitas Pack", "Caramelos Miel"
        };

        List<ProductDef> list = new ArrayList<>(count);
        for (int i = 1; i <= count; i++) {
            String ean = String.format("%s%06d", eanPrefix7, i);
            String cat = cats[i % cats.length];
            String brand = brands[(i * 3) % brands.length];
            String name = String.format("%s %s #%03d", bases[i % bases.length], tag, i);
            BigDecimal cost = BigDecimal.valueOf(220 + ((i * 89) % 2400));
            list.add(new ProductDef(ean, name, brand, cat, "UNIDAD", cost));
        }
        return list;
    }

    private List<ProductDef> buildGenericCatalog(Long companyId) {
        String[] items = {
                "Pancho con aderezos", "Super pancho con papas", "Café al paso chico", "Café al paso grande",
                "Café con leche vaso", "Sándwich de miga JyQ", "Sándwich de miga Salame y Queso",
                "Medialuna de manteca", "Medialuna de grasa", "Empanada criolla horno",
                "Empanada JyQ horno", "Pizzeta individual", "Carga SUBE manual", "Fotocopia B&N A4",
                "Impresión color A4", "Bolsa de hielo 2kg", "Bolsa camiseta", "Vaso descartable pack",
                "Regalo sorpresa kiosco", "Fracción caramelo suelto"
        };
        List<ProductDef> list = new ArrayList<>(items.length);
        for (int i = 0; i < items.length; i++) {
            String code = String.format("INT-%d-%06d", companyId, i + 1);
            String cat = i < 12 ? "KIOSCO" : (i < 16 ? "ALMACEN" : "GOLOSINAS");
            BigDecimal cost = BigDecimal.valueOf(120 + (i * 95));
            list.add(new ProductDef(code, items[i], "GENERICA", cat, "UNIDAD", cost));
        }
        return list;
    }

    private List<Long> insertElements(List<ProductDef> defs, ConfigCache cfg) {
        List<Long> ids = new ArrayList<>(defs.size());
        for (ProductDef d : defs) {
            Long id = jdbc.queryForObject(
                    """
                            INSERT INTO elementos (codigo_barras, nombre, descripcion, marca_id, categoria_id, unidad_medida_id, imagen_url)
                            VALUES (?, ?, ?, ?, ?, ?, NULL)
                            RETURNING id
                            """,
                    Long.class,
                    d.barcode(),
                    d.name(),
                    "Artículo demo " + d.categoryCode(),
                    cfg.id("MARCAS", d.brandCode()),
                    cfg.id("CATEGORIAS", d.categoryCode()),
                    cfg.id("UNIDADES_MEDIDA", d.unitCode())
            );
            ids.add(id);
        }
        return ids;
    }

    private List<ProductRecord> seedKioskProducts(
            Long companyId, Long userId,
            List<Long> sharedElemIds, List<ProductDef> sharedDefs,
            List<Long> exclElemIds, List<ProductDef> exclDefs,
            List<Long> genElemIds, List<ProductDef> genDefs,
            List<Long> supplierIds, ConfigCache cfg, Random rng
    ) {
        List<Long> allElemIds = new ArrayList<>(320);
        List<ProductDef> allDefs = new ArrayList<>(320);
        allElemIds.addAll(sharedElemIds);
        allDefs.addAll(sharedDefs);
        allElemIds.addAll(exclElemIds);
        allDefs.addAll(exclDefs);
        allElemIds.addAll(genElemIds);
        allDefs.addAll(genDefs);

        Long iva21 = cfg.id("ALICUOTAS_IVA", "IVA_21");
        String[] ubicaciones = {"Heladera", "Góndola", "Mostrador", "Depósito"};

        List<ProductRecord> records = new ArrayList<>(allElemIds.size());
        List<Object[]> priceBatch = new ArrayList<>(allElemIds.size() * 3);
        List<Object[]> historyBatch = new ArrayList<>(120);

        Instant now = Instant.now();

        for (int i = 0; i < allElemIds.size(); i++) {
            ProductDef def = allDefs.get(i);
            Long elemId = allElemIds.get(i);
            Long supplierId = supplierIds.get(rng.nextInt(supplierIds.size()));
            String ubicacion = ubicaciones[(i + companyId.intValue()) % ubicaciones.length];

            // Variar costo por kiosco para reflejar aislamiento Multi-Kiosco
            double factor = 0.92 + rng.nextDouble() * 0.18;
            BigDecimal costo = def.baseCost()
                    .multiply(BigDecimal.valueOf(factor))
                    .setScale(2, RoundingMode.HALF_UP)
                    .setScale(4, RoundingMode.HALF_UP);

            // Distribución exacta: 15% críticos (0..47), 5% sin stock (48..63), 5% ocultos (64..79), 75% saludables
            boolean visible = true;
            int stockMin;
            int stockAct;
            int stockIdeal;
            if (i < 48) {
                stockMin = 8 + rng.nextInt(5);
                stockAct = 1 + rng.nextInt(stockMin);
                stockIdeal = 25 + rng.nextInt(16);
            } else if (i < 64) {
                stockMin = 5 + rng.nextInt(6);
                stockAct = 0;
                stockIdeal = 20 + rng.nextInt(11);
            } else if (i < 80) {
                visible = false;
                stockMin = 5;
                stockAct = rng.nextInt(10);
                stockIdeal = 15;
            } else {
                stockMin = 6 + rng.nextInt(7);
                stockAct = 18 + rng.nextInt(73);
                stockIdeal = 30 + rng.nextInt(31);
            }

            Long prodId = jdbc.queryForObject(
                    """
                            INSERT INTO productos (elemento_id, company_id, proveedor_id, iva_config_id,
                                                   precio_costo, stock_actual, stock_minimo, stock_ideal,
                                                   ubicacion, visible, version, precio_actualizado_at)
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0, ?)
                            RETURNING id
                            """,
                    Long.class,
                    elemId, companyId, supplierId, iva21,
                    costo,
                    BigDecimal.valueOf(stockAct).setScale(4, RoundingMode.HALF_UP),
                    BigDecimal.valueOf(stockMin).setScale(4, RoundingMode.HALF_UP),
                    BigDecimal.valueOf(stockIdeal).setScale(4, RoundingMode.HALF_UP),
                    ubicacion, visible,
                    Timestamp.from(now.minusSeconds(rng.nextInt(20) * 86400L))
            );

            // Listas de precios 1..3
            double marginPct = 35.0 + rng.nextInt(21); // 35% .. 55%
            BigDecimal rawL1 = costo.multiply(BigDecimal.valueOf(1.0 + marginPct / 100.0));
            BigDecimal l1 = roundNearest50(rawL1);
            BigDecimal l2 = roundNearest50(l1.multiply(BigDecimal.valueOf(0.95)));
            BigDecimal l3 = roundNearest50(l1.multiply(BigDecimal.valueOf(0.90)));

            BigDecimal m1 = BigDecimal.valueOf(marginPct).setScale(4, RoundingMode.HALF_UP);
            BigDecimal m2 = calcMargin(costo, l2);
            BigDecimal m3 = calcMargin(costo, l3);

            priceBatch.add(new Object[]{prodId, 1, m1, l1});
            priceBatch.add(new Object[]{prodId, 2, m2, l2});
            priceBatch.add(new Object[]{prodId, 3, m3, l3});

            if (historyBatch.size() < 120 && i % 2 == 0) {
                BigDecimal prevCost = costo.multiply(BigDecimal.valueOf(0.90)).setScale(2, RoundingMode.HALF_UP).setScale(4, RoundingMode.HALF_UP);
                BigDecimal prevL1 = roundNearest50(l1.multiply(BigDecimal.valueOf(0.90)));
                String motivo = (i % 4 == 0) ? "AUMENTO_MASIVO" : "INGRESO_STOCK";
                Timestamp fechaCambio = Timestamp.from(now.minusSeconds((1 + rng.nextInt(28)) * 86400L));
                historyBatch.add(new Object[]{prodId, userId, prevCost, costo, prevL1, l1, motivo, fechaCambio});
            }

            records.add(new ProductRecord(prodId, def.name(), costo, l1, l2, l3, visible));
        }

        jdbc.batchUpdate(
                "INSERT INTO productos_precios (producto_id, nro_lista, margen_utilidad, precio_final) VALUES (?, ?, ?, ?)",
                priceBatch
        );
        jdbc.batchUpdate(
                """
                        INSERT INTO historico_precios (producto_id, user_id, precio_costo_anterior, precio_costo_nuevo,
                                                       precio_lista1_anterior, precio_lista1_nuevo, motivo, fecha_cambio)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                        """,
                historyBatch
        );

        return records;
    }

    private void seedOperationalHistory(
            KioskContext ctx,
            List<Long> employeeIds,
            ClientSeed clients,
            List<ProductRecord> allProducts,
            ConfigCache cfg,
            Random rng,
            int kioskNum
    ) {
        List<ProductRecord> sellable = allProducts.stream().filter(ProductRecord::visible).toList();
        Long mpEfectivo = cfg.id("METODOS_PAGO", "EFECTIVO");
        Long mpTransfer = cfg.id("METODOS_PAGO", "TRANSFERENCIA");
        Long mpDebito = cfg.id("METODOS_PAGO", "DEBITO");
        Long mpCredito = cfg.id("METODOS_PAGO", "CREDITO");
        Long mpFiado = cfg.id("METODOS_PAGO", "FIADO");

        Long ttManana = cfg.id("TIPO_TURNO", "MANANA");
        Long ttTarde = cfg.id("TIPO_TURNO", "TARDE");
        Long ttNoche = cfg.id("TIPO_TURNO", "NOCHE");

        Long motIngCambio = cfg.id("MOTIVO_INGRESO", "INGRESO_CAMBIO");
        Long motIngBanco = cfg.id("MOTIVO_INGRESO", "CAMBIO_BANCO");
        Long motEgrProv = cfg.id("MOTIVO_EGRESO", "PAGO_PROVEEDOR");
        Long motEgrGasto = cfg.id("MOTIVO_EGRESO", "GASTOS_LOCAL");
        Long motEgrInsumos = cfg.id("MOTIVO_EGRESO", "INSUMOS_LOCAL");

        Long[] motDevoluciones = {
                cfg.id("MOTIVO_DEVOLUCION", "ERROR_CARGA"),
                cfg.id("MOTIVO_DEVOLUCION", "PRODUCTO_DEFECTUOSO"),
                cfg.id("MOTIVO_DEVOLUCION", "CAMBIO_CLIENTE"),
                cfg.id("MOTIVO_DEVOLUCION", "ERROR_COBRO")
        };

        LocalDate today = LocalDate.now(AR_ZONE);
        Instant nowInstant = Instant.now();

        // Cargos vencidos históricos para los 2 clientes SUSPENDIDOS
        for (int sIdx = 0; sIdx < clients.suspended().size(); sIdx++) {
            Long cliId = clients.suspended().get(sIdx);
            for (int c = 0; c < 2; c++) {
                BigDecimal amount = BigDecimal.valueOf(12500 + rng.nextInt(15) * 1000L).setScale(4, RoundingMode.HALF_UP);
                Instant fechaCargo = today.minusDays(22 + c * 3L).atTime(11, 30).atZone(AR_ZONE).toInstant();
                jdbc.update("""
                                INSERT INTO cuenta_corriente_movimientos
                                    (cliente_id, venta_id, caja_sesion_id, metodo_pago_config_id, user_id,
                                     tipo_movimiento, monto, descripcion, fecha)
                                VALUES (?, NULL, NULL, ?, ?, 'CARGO', ?, ?, ?)
                                """,
                        cliId, mpFiado, ctx.userId(), amount,
                        "Saldo histórico pendiente #" + (c + 1), Timestamp.from(fechaCargo)
                );
            }
        }

        // Calcular cuotas diarias de ventas (~785 pasadas + 15 hoy = 800 K1; ~385 pasadas + 15 hoy = 400 K2)
        int salesToday = 15;
        int pastTarget = ctx.targetSales() - salesToday;
        int[] dailyQuotas = distributeSalesAcrossDays(today, 29, pastTarget);

        int voucherSeq = kioskNum * 100000;
        int f10ConciliadasCreated = 0;
        int f10EnEsperaCreated = 0;
        int f10ConciliadasTarget = 12;
        int f10EnEsperaTarget = 4;
        int returnsCreated = 0;
        int returnsCashCount = 0;
        int returnsTransferCount = 0;
        int returnsFiadoCount = 0;
        int safeBoxTotal = 0;
        int safeBoxPending = 0;
        int safeBoxError = 0;
        int[] discrepOffsets = {-1500, -500, 400, -800, 250, -2000, 600, -1000};
        int closedShiftCounter = 0;

        // Track fiado sales eligible for refund via ABONO CC
        List<SeededSaleRef> fiadoSalesForReturn = new ArrayList<>();
        List<SeededSaleRef> recentSalesForReturn = new ArrayList<>();
        Map<Long, Instant> latestSaleByProduct = new HashMap<>();

        // 29 jornadas CERRADAS (dayOffset = 29 .. 1)
        for (int dayOffset = 29; dayOffset >= 1; dayOffset--) {
            LocalDate day = today.minusDays(dayOffset);
            DayOfWeek dow = day.getDayOfWeek();
            boolean hasNightShift = (dow == DayOfWeek.FRIDAY || dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY)
                    || (dayOffset % 4 == 0);
            int shiftCount = hasNightShift ? 3 : 2;

            BigDecimal fondoInicial = BigDecimal.valueOf(25000 + (dayOffset % 4) * 5000L).setScale(4, RoundingMode.HALF_UP);
            Instant jStart = day.atTime(8, 0).atZone(AR_ZONE).toInstant();
            Instant jEnd = hasNightShift
                    ? day.plusDays(1).atTime(2, 30).atZone(AR_ZONE).toInstant()
                    : day.atTime(23, 30).atZone(AR_ZONE).toInstant();

            Long empOpen = employeeIds.get(dayOffset % employeeIds.size());
            Long empClose = employeeIds.get((dayOffset + shiftCount - 1) % employeeIds.size());

            Long jornadaId = jdbc.queryForObject(
                    """
                            INSERT INTO jornadas_comerciales
                                (company_id, abierta_por_user_id, cerrada_por_user_id,
                                 abierta_por_empleado_id, cerrada_por_empleado_id,
                                 fecha_apertura, fecha_cierre, fondo_inicial, saldo_final_consolidado,
                                 estado, observaciones)
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'CERRADA', ?)
                            RETURNING id
                            """,
                    Long.class,
                    ctx.companyId(), ctx.userId(), ctx.userId(),
                    empOpen, empClose,
                    Timestamp.from(jStart), Timestamp.from(jEnd),
                    fondoInicial, fondoInicial,
                    hasNightShift ? "Jornada extendida con cruce 00:00 hs" : "Jornada regular"
            );

            int daySales = dailyQuotas[29 - dayOffset];
            Long prevTurnoId = null;
            BigDecimal prevCajaFinalReal = fondoInicial;

            for (int s = 0; s < shiftCount; s++) {
                Long tipoTurno = s == 0 ? ttManana : (s == 1 ? ttTarde : ttNoche);
                Instant sStart;
                Instant sEnd;
                if (s == 0) {
                    sStart = day.atTime(8, 0).atZone(AR_ZONE).toInstant();
                    sEnd = day.atTime(16, 0).atZone(AR_ZONE).toInstant();
                } else if (s == 1) {
                    sStart = day.atTime(16, 0).atZone(AR_ZONE).toInstant();
                    sEnd = day.atTime(23, 30).atZone(AR_ZONE).toInstant();
                } else {
                    sStart = day.atTime(23, 30).atZone(AR_ZONE).toInstant();
                    sEnd = day.plusDays(1).atTime(2, 30).atZone(AR_ZONE).toInstant();
                }

                Long empId = employeeIds.get((dayOffset + s) % employeeIds.size());
                Long turnoId = jdbc.queryForObject(
                        """
                                INSERT INTO turnos
                                    (company_id, user_id, empleado_id, tipo_turno_config_id,
                                     jornada_id, turno_anterior_id, saldo_heredado,
                                     fecha_apertura, fecha_cierre, estado, observaciones)
                                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'CERRADO', ?)
                                RETURNING id
                                """,
                        Long.class,
                        ctx.companyId(), ctx.userId(), empId, tipoTurno,
                        jornadaId, prevTurnoId, prevCajaFinalReal,
                        Timestamp.from(sStart), Timestamp.from(sEnd),
                        s == 2 ? "Turno noche cruzando medianoche" : "Turno cerrado normal"
                );

                Long cajaSesionId = jdbc.queryForObject(
                        """
                                INSERT INTO caja_sesiones
                                    (company_id, turno_id, user_id, fecha_apertura, saldo_inicial,
                                     fecha_cierre, saldo_final_teorico, saldo_final_real, diferencia,
                                     detalle_billetes, estado)
                                VALUES (?, ?, ?, ?, ?, ?, ?, ?, 0, '{}'::jsonb, 'CERRADA')
                                RETURNING id
                                """,
                        Long.class,
                        ctx.companyId(), turnoId, ctx.userId(),
                        Timestamp.from(sStart), prevCajaFinalReal,
                        Timestamp.from(sEnd), prevCajaFinalReal, prevCajaFinalReal
                );

                int shiftSales = (s == shiftCount - 1)
                        ? daySales - (daySales / shiftCount) * (shiftCount - 1)
                        : daySales / shiftCount;

                for (int v = 0; v < shiftSales; v++) {
                    voucherSeq++;
                    Instant vTime = randomBetween(sStart, sEnd, rng);
                    boolean makeF10Conciliada = f10ConciliadasCreated < f10ConciliadasTarget
                            && (dayOffset <= 24 && v == 1 && s == 0 && dayOffset % 2 == 0);
                    boolean makeF10EnEspera = !makeF10Conciliada
                            && f10EnEsperaCreated < 2
                            && (dayOffset == 1 && s == shiftCount - 1 && v < 2);

                    SeededSaleRef ref = insertSale(
                            ctx, turnoId, cajaSesionId, voucherSeq, vTime,
                            sellable, clients, cfg, rng,
                            makeF10Conciliada, makeF10EnEspera,
                            mpEfectivo, mpTransfer, mpDebito, mpCredito, mpFiado,
                            latestSaleByProduct
                    );
                    if (makeF10Conciliada) f10ConciliadasCreated++;
                    if (makeF10EnEspera) f10EnEsperaCreated++;
                    if (ref != null) {
                        if (ref.clientId() != null) {
                            fiadoSalesForReturn.add(ref);
                        }
                        if (dayOffset <= 12) {
                            recentSalesForReturn.add(ref);
                        }
                    }
                }

                // Abono parcial de clientes deudores en efectivo o transferencia
                if (s == 1 && dayOffset % 2 == 0) {
                    Long debtorId = clients.debtors().get((dayOffset / 2) % clients.debtors().size());
                    BigDecimal abono = BigDecimal.valueOf(1500 + rng.nextInt(5) * 500L).setScale(4, RoundingMode.HALF_UP);
                    boolean cash = (dayOffset % 4 == 0);
                    Instant tAbono = randomBetween(sStart, sEnd, rng);
                    jdbc.update("""
                                    INSERT INTO cuenta_corriente_movimientos
                                        (cliente_id, venta_id, caja_sesion_id, metodo_pago_config_id, user_id,
                                         tipo_movimiento, monto, descripcion, fecha)
                                    VALUES (?, NULL, ?, ?, ?, 'ABONO', ?, ?, ?)
                                    """,
                            debtorId, cajaSesionId, cash ? mpEfectivo : mpTransfer,
                            ctx.userId(), abono,
                            cash ? "Pago a cuenta en efectivo" : "Transferencia a cuenta corriente",
                            Timestamp.from(tAbono)
                    );
                }

                // Movimientos de caja (ingresos / egresos)
                if ((dayOffset + s) % 2 == 0) {
                    boolean esIngreso = ((dayOffset + s) % 4 == 0);
                    BigDecimal movMonto = esIngreso
                            ? BigDecimal.valueOf(5000 + rng.nextInt(4) * 2500L).setScale(4, RoundingMode.HALF_UP)
                            : BigDecimal.valueOf(2500 + rng.nextInt(5) * 1500L).setScale(4, RoundingMode.HALF_UP);
                    Long motId = esIngreso
                            ? (rng.nextBoolean() ? motIngCambio : motIngBanco)
                            : (rng.nextBoolean() ? motEgrProv : (rng.nextBoolean() ? motEgrGasto : motEgrInsumos));
                    String destino = esIngreso
                            ? (rng.nextBoolean() ? "Caja Local" : "Banco / Transferencia")
                            : (motId.equals(motEgrProv) ? "Proveedor" : "Caja Local");
                    String desc = esIngreso ? "Refuerzo de cambio para caja" : "Pago menor / gasto operativo turno";
                    Instant tMov = randomBetween(sStart, sEnd, rng);

                    jdbc.update("""
                                    INSERT INTO caja_movimientos
                                        (caja_sesion_id, user_id, tipo_movimiento_config_id, destino,
                                         es_ingreso, monto, descripcion, referencia_externa, comprobante_url, fecha_movimiento)
                                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, NULL, ?)
                                    """,
                            cajaSesionId, ctx.userId(), motId, destino,
                            esIngreso, movMonto, desc, "MOV-" + cajaSesionId, Timestamp.from(tMov)
                    );
                }

                // Devoluciones (distribuir 14 pasadas + 1 hoy = 15)
                if (returnsCreated < 13 && dayOffset <= 12 && s == shiftCount - 1) {
                    boolean wantFiado = returnsFiadoCount < 4 && !fiadoSalesForReturn.isEmpty();
                    boolean wantTransfer = !wantFiado && returnsTransferCount < 5;
                    if (wantFiado) {
                        SeededSaleRef target = fiadoSalesForReturn.remove(fiadoSalesForReturn.size() - 1);
                        if (insertReturn(ctx, turnoId, target, motDevoluciones[returnsCreated % motDevoluciones.length],
                                mpFiado, true, returnsCreated % 3 == 0, sEnd, rng)) {
                            returnsFiadoCount++;
                            returnsCreated++;
                        }
                    } else if (!recentSalesForReturn.isEmpty()) {
                        SeededSaleRef target = recentSalesForReturn.remove(recentSalesForReturn.size() - 1);
                        Long refundMethod = wantTransfer ? mpTransfer : mpEfectivo;
                        if (insertReturn(ctx, turnoId, target, motDevoluciones[returnsCreated % motDevoluciones.length],
                                refundMethod, false, returnsCreated % 3 == 0, sEnd, rng)) {
                            if (wantTransfer) returnsTransferCount++;
                            else returnsCashCount++;
                            returnsCreated++;
                        }
                    }
                }

                // Retiro a caja fuerte (cuidando que no supere el teórico razonable)
                BigDecimal currentTheoretical = computeTheoreticalCash(prevCajaFinalReal, turnoId, cajaSesionId);
                if (safeBoxTotal < 22 && s == shiftCount - 1 && currentTheoretical.compareTo(BigDecimal.valueOf(28000)) > 0) {
                    BigDecimal retiro = BigDecimal.valueOf(10000 + rng.nextInt(3) * 5000L).setScale(4, RoundingMode.HALF_UP);
                    if (currentTheoretical.subtract(retiro).compareTo(BigDecimal.valueOf(15000)) >= 0) {
                        String syncStatus;
                        int intentos;
                        Timestamp syncTs;
                        if (safeBoxPending < 3 && dayOffset <= 4) {
                            syncStatus = "PENDIENTE_SYNC";
                            intentos = 0;
                            syncTs = null;
                            safeBoxPending++;
                        } else if (safeBoxError < 2 && dayOffset <= 8) {
                            syncStatus = "ERROR";
                            intentos = 3;
                            syncTs = null;
                            safeBoxError++;
                        } else {
                            syncStatus = "SINCRONIZADO";
                            intentos = 1;
                            syncTs = Timestamp.from(sEnd);
                        }
                        jdbc.update("""
                                        INSERT INTO retiros_caja_fuerte
                                            (caja_sesion_id, user_id, monto, fecha_retiro, observaciones,
                                             sync_status, sync_intentos, fecha_sincronizacion)
                                        VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                                        """,
                                cajaSesionId, ctx.userId(), retiro, Timestamp.from(sEnd.minusSeconds(600)),
                                "Retiro cierre de turno " + day, syncStatus, intentos, syncTs
                        );
                        safeBoxTotal++;
                    }
                }

                // Finalizar caja_sesiones exactamente con la fórmula de TreasuryService (RN-CAJ-01 & RN-CAJ-04)
                BigDecimal teoricoFinal = computeTheoreticalCash(prevCajaFinalReal, turnoId, cajaSesionId);
                BigDecimal delta = ZERO4;
                if (closedShiftCounter % 8 == 3) {
                    delta = BigDecimal.valueOf(discrepOffsets[(closedShiftCounter / 8) % discrepOffsets.length])
                            .setScale(4, RoundingMode.HALF_UP);
                }
                BigDecimal realFinal = teoricoFinal.add(delta).max(ZERO4).setScale(4, RoundingMode.HALF_UP);
                BigDecimal diff = realFinal.subtract(teoricoFinal).setScale(4, RoundingMode.HALF_UP);
                String cajaEstado = diff.compareTo(BigDecimal.ZERO) == 0 ? "CERRADA" : "DESCUADRADA";
                String billetesJson = buildBillsJson(realFinal);

                jdbc.update("""
                                UPDATE caja_sesiones
                                SET saldo_final_teorico = ?,
                                    saldo_final_real = ?,
                                    diferencia = ?,
                                    detalle_billetes = CAST(? AS jsonb),
                                    estado = ?
                                WHERE id = ?
                                """,
                        teoricoFinal, realFinal, diff, billetesJson, cajaEstado, cajaSesionId
                );

                prevTurnoId = turnoId;
                prevCajaFinalReal = realFinal;
                closedShiftCounter++;
            }

            jdbc.update(
                    "UPDATE jornadas_comerciales SET saldo_final_consolidado = ? WHERE id = ?",
                    prevCajaFinalReal, jornadaId
            );
        }

        // Jornada ABIERTA HOY + 1 Turno ABIERTO + 1 Caja Sesión ABIERTA
        LocalDateTime todayStartDt = today.atTime(LocalTime.of(8, 0));
        Instant todayStart = todayStartDt.atZone(AR_ZONE).toInstant();
        if (todayStart.isAfter(nowInstant.minusSeconds(3600))) {
            todayStart = nowInstant.minusSeconds(7200);
        }
        BigDecimal todayFondo = BigDecimal.valueOf(35000).setScale(4, RoundingMode.HALF_UP);
        Long todayEmp = employeeIds.get(0);

        Long openJornadaId = jdbc.queryForObject(
                """
                        INSERT INTO jornadas_comerciales
                            (company_id, abierta_por_user_id, abierta_por_empleado_id,
                             fecha_apertura, fondo_inicial, estado, observaciones)
                        VALUES (?, ?, ?, ?, ?, 'ABIERTA', 'Jornada demo activa')
                        RETURNING id
                        """,
                Long.class,
                ctx.companyId(), ctx.userId(), todayEmp,
                Timestamp.from(todayStart), todayFondo
        );

        Long openTurnoId = jdbc.queryForObject(
                """
                        INSERT INTO turnos
                            (company_id, user_id, empleado_id, tipo_turno_config_id,
                             jornada_id, turno_anterior_id, saldo_heredado,
                             fecha_apertura, estado, observaciones)
                        VALUES (?, ?, ?, ?, ?, NULL, ?, ?, 'ABIERTO', 'Turno demo abierto para operar en vivo')
                        RETURNING id
                        """,
                Long.class,
                ctx.companyId(), ctx.userId(), todayEmp, ttManana,
                openJornadaId, todayFondo, Timestamp.from(todayStart)
        );

        Long openCajaId = jdbc.queryForObject(
                """
                        INSERT INTO caja_sesiones
                            (company_id, turno_id, user_id, fecha_apertura, saldo_inicial, estado)
                        VALUES (?, ?, ?, ?, ?, 'ABIERTA')
                        RETURNING id
                        """,
                Long.class,
                ctx.companyId(), openTurnoId, ctx.userId(), Timestamp.from(todayStart), todayFondo
        );

        // 15 ventas en el turno abierto de hoy (incluye 2 F10 EN_ESPERA para probar alertas RN-TUR-05)
        for (int v = 0; v < salesToday; v++) {
            voucherSeq++;
            Instant vTime = randomBetween(todayStart, nowInstant.minusSeconds(60), rng);
            boolean makeF10EnEspera = f10EnEsperaCreated < f10EnEsperaTarget && (v == 3 || v == 9);
            SeededSaleRef ref = insertSale(
                    ctx, openTurnoId, openCajaId, voucherSeq, vTime,
                    sellable, clients, cfg, rng,
                    false, makeF10EnEspera,
                    mpEfectivo, mpTransfer, mpDebito, mpCredito, mpFiado,
                    latestSaleByProduct
            );
            if (makeF10EnEspera) f10EnEsperaCreated++;
            if (ref != null) recentSalesForReturn.add(ref);
        }

        // 1-2 devoluciones en el turno abierto hasta completar ~15 por kiosco
        while (returnsCreated < 15 && !recentSalesForReturn.isEmpty()) {
            SeededSaleRef target = recentSalesForReturn.remove(recentSalesForReturn.size() - 1);
            Long method = (returnsCreated % 2 == 0) ? mpEfectivo : mpTransfer;
            if (insertReturn(ctx, openTurnoId, target, motDevoluciones[returnsCreated % motDevoluciones.length],
                    method, false, false, nowInstant.minusSeconds(30), rng)) {
                returnsCreated++;
            }
        }

        // 2 movimientos y 1 retiro pendiente en el turno abierto
        jdbc.update("""
                        INSERT INTO caja_movimientos
                            (caja_sesion_id, user_id, tipo_movimiento_config_id, destino,
                             es_ingreso, monto, descripcion, referencia_externa, fecha_movimiento)
                        VALUES (?, ?, ?, 'Caja Local', TRUE, 5000.0000, 'Refuerzo de cambio mañana', 'MOV-HOY-1', ?)
                        """,
                openCajaId, ctx.userId(), motIngCambio, Timestamp.from(todayStart.plusSeconds(900))
        );
        jdbc.update("""
                        INSERT INTO caja_movimientos
                            (caja_sesion_id, user_id, tipo_movimiento_config_id, destino,
                             es_ingreso, monto, descripcion, referencia_externa, fecha_movimiento)
                        VALUES (?, ?, ?, 'Proveedor', FALSE, 3500.0000, 'Pago delivery agua', 'MOV-HOY-2', ?)
                        """,
                openCajaId, ctx.userId(), motEgrProv, Timestamp.from(randomBetween(todayStart, nowInstant.minusSeconds(60), rng))
        );
        jdbc.update("""
                        INSERT INTO retiros_caja_fuerte
                            (caja_sesion_id, user_id, monto, fecha_retiro, observaciones, sync_status, sync_intentos)
                        VALUES (?, ?, 10000.0000, ?, 'Retiro preventivo turno abierto', 'PENDIENTE_SYNC', 0)
                        """,
                openCajaId, ctx.userId(), Timestamp.from(randomBetween(todayStart, nowInstant.minusSeconds(60), rng))
        );

        // Garantizar que cada cliente deudor ACTIVO tenga saldo positivo consistente
        for (Long debtorId : clients.debtors()) {
            BigDecimal currentBal = jdbc.queryForObject(
                    "SELECT COALESCE(SUM(CASE WHEN tipo_movimiento = 'CARGO' THEN monto ELSE -monto END), 0) "
                            + "FROM cuenta_corriente_movimientos WHERE cliente_id = ?",
                    BigDecimal.class,
                    debtorId
            );
            if (currentBal == null || currentBal.compareTo(BigDecimal.ZERO) <= 0) {
                BigDecimal extraCargo = BigDecimal.valueOf(6000 + rng.nextInt(10) * 1000L).setScale(4, RoundingMode.HALF_UP);
                jdbc.update("""
                                INSERT INTO cuenta_corriente_movimientos
                                    (cliente_id, venta_id, caja_sesion_id, metodo_pago_config_id, user_id,
                                     tipo_movimiento, monto, descripcion, fecha)
                                VALUES (?, NULL, NULL, ?, ?, 'CARGO', ?, 'Fiado histórico de mostrador', ?)
                                """,
                        debtorId, mpFiado, ctx.userId(), extraCargo,
                        Timestamp.from(today.minusDays(10).atTime(18, 0).atZone(AR_ZONE).toInstant())
                );
            }
        }

        // Sincronizar clientes.saldo_actual exactamente desde cuenta_corriente_movimientos
        jdbc.update("""
                UPDATE clientes c
                SET saldo_actual = COALESCE((
                    SELECT SUM(CASE WHEN m.tipo_movimiento = 'CARGO' THEN m.monto ELSE -m.monto END)
                    FROM cuenta_corriente_movimientos m
                    WHERE m.cliente_id = c.id
                ), 0)
                WHERE c.company_id = ?
                """, ctx.companyId());

        // Actualizar ultima_venta_at en productos vendidos
        if (!latestSaleByProduct.isEmpty()) {
            List<Object[]> batch = latestSaleByProduct.entrySet().stream()
                    .map(e -> new Object[]{Timestamp.from(e.getValue()), e.getKey()})
                    .toList();
            jdbc.batchUpdate("UPDATE productos SET ultima_venta_at = ? WHERE id = ?", batch);
        }

        log.info("DemoStressSeedInitializer: '{}' listo (f10Conc={}, f10Esp={}, dev={}, devFiado={}, safeBox={})",
                ctx.companyName(), f10ConciliadasCreated, f10EnEsperaCreated, returnsCreated, returnsFiadoCount, safeBoxTotal);
    }

    private SeededSaleRef insertSale(
            KioskContext ctx,
            Long turnoId,
            Long cajaSesionId,
            int voucherSeq,
            Instant vTime,
            List<ProductRecord> sellable,
            ClientSeed clients,
            ConfigCache cfg,
            Random rng,
            boolean isF10Conciliada,
            boolean isF10EnEspera,
            Long mpEfectivo,
            Long mpTransfer,
            Long mpDebito,
            Long mpCredito,
            Long mpFiado,
            Map<Long, Instant> latestSaleByProduct
    ) {
        String voucher = String.format("TKT-%06d", voucherSeq);

        if (isF10Conciliada || isF10EnEspera) {
            ProductRecord impProd = sellable.get(rng.nextInt(sellable.size()));
            BigDecimal qty = BigDecimal.valueOf(1 + rng.nextInt(2)).setScale(4, RoundingMode.HALF_UP);
            BigDecimal total = impProd.l1().multiply(qty).setScale(4, RoundingMode.HALF_UP);
            String desc = isF10EnEspera ? "Varios mostrador sin código" : "Artículo rápido conciliado";

            Long ventaId = jdbc.queryForObject(
                    """
                            INSERT INTO ventas (company_id, turno_id, user_id, cliente_id, nro_comprobante, total, estado, fecha)
                            VALUES (?, ?, ?, NULL, ?, ?, 'CONFIRMADA', ?) RETURNING id
                            """,
                    Long.class,
                    ctx.companyId(), turnoId, ctx.userId(), voucher, total, Timestamp.from(vTime)
            );
            Long detId = jdbc.queryForObject(
                    """
                            INSERT INTO detalle_ventas
                                (venta_id, producto_id, descripcion_manual, es_rapido, nro_lista,
                                 cantidad, precio_unitario_aplicado, descuento, costo_unitario_historico, subtotal)
                            VALUES (?, NULL, ?, TRUE, 1, 1.0000, ?, 0.0000, 0.0000, ?) RETURNING id
                            """,
                    Long.class,
                    ventaId, desc, total, total
            );
            jdbc.update(
                    "INSERT INTO pagos_venta (venta_id, metodo_pago_config_id, monto) VALUES (?, ?, ?)",
                    ventaId, mpEfectivo, total
            );

            if (isF10EnEspera) {
                jdbc.update("""
                                INSERT INTO ventas_rapidas_pendientes
                                    (detalle_venta_id, monto_original, saldo_pendiente, estado, conciliado_por_user_id, conciliado_at)
                                VALUES (?, ?, ?, 'EN_ESPERA', NULL, NULL)
                                """,
                        detId, total, total
                );
            } else {
                Long vrpId = jdbc.queryForObject(
                        """
                                INSERT INTO ventas_rapidas_pendientes
                                    (detalle_venta_id, monto_original, saldo_pendiente, estado, conciliado_por_user_id, conciliado_at)
                                VALUES (?, ?, 0.0000, 'CONCILIADA', ?, ?) RETURNING id
                                """,
                        Long.class,
                        detId, total, ctx.userId(), Timestamp.from(vTime.plusSeconds(1200))
                );
                jdbc.update("""
                                INSERT INTO ventas_rapidas_imputaciones
                                    (venta_rapida_id, producto_id, cantidad, monto_imputado, costo_unitario_historico, created_at)
                                VALUES (?, ?, ?, ?, ?, ?)
                                """,
                        vrpId, impProd.id(), qty, total, impProd.costo(), Timestamp.from(vTime.plusSeconds(1200))
                );
            }
            return null; // No usar F10 para devoluciones
        }

        // Selección de medio de pago
        int roll = rng.nextInt(100);
        boolean isCombined = false;
        boolean isFiado = false;
        Long mp1 = mpEfectivo;
        Long mp2 = null;
        if (roll < 42) {
            mp1 = mpEfectivo;
        } else if (roll < 64) {
            mp1 = mpTransfer;
        } else if (roll < 78) {
            mp1 = mpDebito;
        } else if (roll < 86) {
            mp1 = mpCredito;
        } else if (roll < 94) {
            isCombined = true;
            mp1 = mpEfectivo;
            mp2 = rng.nextBoolean() ? mpTransfer : mpDebito;
        } else {
            isFiado = true;
            mp1 = mpFiado;
        }

        Long clientId = isFiado ? clients.debtors().get(rng.nextInt(clients.debtors().size())) : null;
        int lineCount = 1 + rng.nextInt(4);
        List<LineSpec> lines = new ArrayList<>(lineCount);
        BigDecimal total = ZERO4;

        for (int l = 0; l < lineCount; l++) {
            ProductRecord prod = sellable.get(rng.nextInt(sellable.size()));
            int nroLista = (rng.nextInt(10) < 8) ? 1 : (rng.nextBoolean() ? 2 : 3);
            BigDecimal unitPrice = switch (nroLista) {
                case 2 -> prod.l2();
                case 3 -> prod.l3();
                default -> prod.l1();
            };
            BigDecimal qty = BigDecimal.valueOf(1 + rng.nextInt(3)).setScale(4, RoundingMode.HALF_UP);
            BigDecimal subtotal = unitPrice.multiply(qty).setScale(4, RoundingMode.HALF_UP);
            total = total.add(subtotal).setScale(4, RoundingMode.HALF_UP);
            lines.add(new LineSpec(prod.id(), nroLista, qty, unitPrice, prod.costo(), subtotal));
            latestSaleByProduct.merge(prod.id(), vTime, (a, b) -> a.isAfter(b) ? a : b);
        }

        Long ventaId = jdbc.queryForObject(
                """
                        INSERT INTO ventas (company_id, turno_id, user_id, cliente_id, nro_comprobante, total, estado, fecha)
                        VALUES (?, ?, ?, ?, ?, ?, 'CONFIRMADA', ?) RETURNING id
                        """,
                Long.class,
                ctx.companyId(), turnoId, ctx.userId(), clientId, voucher, total, Timestamp.from(vTime)
        );

        List<SeededLineRef> lineRefs = new ArrayList<>(lines.size());
        for (LineSpec ls : lines) {
            Long detId = jdbc.queryForObject(
                    """
                            INSERT INTO detalle_ventas
                                (venta_id, producto_id, descripcion_manual, es_rapido, nro_lista,
                                 cantidad, precio_unitario_aplicado, descuento, costo_unitario_historico, subtotal)
                            VALUES (?, ?, NULL, FALSE, ?, ?, ?, 0.0000, ?, ?) RETURNING id
                            """,
                    Long.class,
                    ventaId, ls.productId(), ls.nroLista(), ls.qty(), ls.unitPrice(), ls.costo(), ls.subtotal()
            );
            lineRefs.add(new SeededLineRef(detId, ls.productId(), ls.qty(), ls.unitPrice(), ls.subtotal()));
        }

        if (isCombined) {
            BigDecimal leg1 = total.multiply(BigDecimal.valueOf(0.5)).setScale(2, RoundingMode.HALF_UP).setScale(4, RoundingMode.HALF_UP);
            BigDecimal leg2 = total.subtract(leg1).setScale(4, RoundingMode.HALF_UP);
            if (leg1.compareTo(BigDecimal.ZERO) > 0 && leg2.compareTo(BigDecimal.ZERO) > 0) {
                jdbc.update("INSERT INTO pagos_venta (venta_id, metodo_pago_config_id, monto) VALUES (?, ?, ?)", ventaId, mp1, leg1);
                jdbc.update("INSERT INTO pagos_venta (venta_id, metodo_pago_config_id, monto) VALUES (?, ?, ?)", ventaId, mp2, leg2);
            } else {
                jdbc.update("INSERT INTO pagos_venta (venta_id, metodo_pago_config_id, monto) VALUES (?, ?, ?)", ventaId, mp1, total);
            }
        } else {
            jdbc.update("INSERT INTO pagos_venta (venta_id, metodo_pago_config_id, monto) VALUES (?, ?, ?)", ventaId, mp1, total);
        }

        if (isFiado && clientId != null) {
            jdbc.update("""
                            INSERT INTO cuenta_corriente_movimientos
                                (cliente_id, venta_id, caja_sesion_id, metodo_pago_config_id, user_id,
                                 tipo_movimiento, monto, descripcion, fecha)
                            VALUES (?, ?, NULL, ?, ?, 'CARGO', ?, ?, ?)
                            """,
                    clientId, ventaId, mpFiado, ctx.userId(), total,
                    "Compra fiada " + voucher, Timestamp.from(vTime)
            );
        }

        return new SeededSaleRef(ventaId, clientId, total, lineRefs);
    }

    private boolean insertReturn(
            KioskContext ctx,
            Long turnoId,
            SeededSaleRef sale,
            Long motivoId,
            Long metodoReintegroId,
            boolean isFiadoAbono,
            boolean fullReturn,
            Instant fecha,
            Random rng
    ) {
        if (sale.lines().isEmpty()) {
            return false;
        }
        if (isFiadoAbono && sale.clientId() == null) {
            return false;
        }

        List<SeededLineRef> selected = fullReturn ? sale.lines() : List.of(sale.lines().get(0));
        BigDecimal totalRefund = ZERO4;
        for (SeededLineRef l : selected) {
            BigDecimal qty = fullReturn ? l.qty() : SCALE_UNIT;
            BigDecimal amount = fullReturn ? l.subtotal() : l.unitPrice();
            totalRefund = totalRefund.add(amount).setScale(4, RoundingMode.HALF_UP);
        }
        if (totalRefund.compareTo(BigDecimal.ZERO) <= 0) {
            return false;
        }

        Long devId = jdbc.queryForObject(
                """
                        INSERT INTO devoluciones_venta
                            (venta_id, turno_id, user_id, motivo_devolucion_config_id,
                             metodo_reintegro_config_id, reintegro_stock, monto_devuelto, observaciones, fecha)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id
                        """,
                Long.class,
                sale.ventaId(), turnoId, ctx.userId(), motivoId,
                metodoReintegroId, rng.nextBoolean(), totalRefund,
                fullReturn ? "Devolución total demo" : "Devolución parcial demo",
                Timestamp.from(fecha)
        );

        for (SeededLineRef l : selected) {
            BigDecimal qty = fullReturn ? l.qty() : SCALE_UNIT;
            BigDecimal amount = fullReturn ? l.subtotal() : l.unitPrice();
            jdbc.update("""
                            INSERT INTO devoluciones_venta_detalle
                                (devolucion_id, detalle_venta_id, producto_id, cantidad, monto_reintegro)
                            VALUES (?, ?, ?, ?, ?)
                            """,
                    devId, l.detalleVentaId(), l.productId(), qty, amount
            );
        }

        if (isFiadoAbono && sale.clientId() != null) {
            jdbc.update("""
                            INSERT INTO cuenta_corriente_movimientos
                                (cliente_id, venta_id, caja_sesion_id, metodo_pago_config_id, user_id,
                                 tipo_movimiento, monto, descripcion, fecha)
                            VALUES (?, ?, NULL, ?, ?, 'ABONO', ?, ?, ?)
                            """,
                    sale.clientId(), sale.ventaId(), metodoReintegroId, ctx.userId(),
                    totalRefund, "Nota de crédito por devolución venta #" + sale.ventaId(),
                    Timestamp.from(fecha)
            );
        }

        String targetState = fullReturn ? "ANULADA" : "DEVUELTA_PARCIAL";
        jdbc.update("UPDATE ventas SET estado = ? WHERE id = ?", targetState, sale.ventaId());
        return true;
    }

    private BigDecimal computeTheoreticalCash(BigDecimal saldoInicial, Long turnoId, Long cajaSesionId) {
        BigDecimal ventasEfectivo = nz(externalCashFlowsPort.sumVentasEfectivoByTurno(turnoId));
        BigDecimal abonosEfectivo = nz(externalCashFlowsPort.sumAbonosFiadosEfectivoByCajaSesion(cajaSesionId));
        BigDecimal retiros = nz(externalCashFlowsPort.sumRetirosCajaFuerteByCajaSesion(cajaSesionId));
        BigDecimal devEfectivo = nz(externalCashFlowsPort.sumDevolucionesEfectivoByTurno(turnoId));

        BigDecimal ingManual = nz(jdbc.queryForObject(
                "SELECT COALESCE(SUM(monto), 0) FROM caja_movimientos WHERE caja_sesion_id = ? AND es_ingreso = TRUE",
                BigDecimal.class, cajaSesionId
        ));
        BigDecimal egrManual = nz(jdbc.queryForObject(
                "SELECT COALESCE(SUM(monto), 0) FROM caja_movimientos WHERE caja_sesion_id = ? AND es_ingreso = FALSE",
                BigDecimal.class, cajaSesionId
        ));

        return saldoInicial
                .add(ventasEfectivo)
                .add(abonosEfectivo)
                .add(ingManual)
                .subtract(egrManual)
                .subtract(retiros)
                .subtract(devEfectivo)
                .setScale(4, RoundingMode.HALF_UP);
    }

    private static String buildBillsJson(BigDecimal amount) {
        long rem = Math.max(0L, amount.setScale(0, RoundingMode.DOWN).longValue());
        long b10000 = rem / 10000; rem %= 10000;
        long b2000 = rem / 2000; rem %= 2000;
        long b1000 = rem / 1000; rem %= 1000;
        long b500 = rem / 500; rem %= 500;
        long b100 = rem / 100;
        return String.format("{\"10000\":%d,\"2000\":%d,\"1000\":%d,\"500\":%d,\"100\":%d}",
                b10000, b2000, b1000, b500, b100);
    }

    private static int[] distributeSalesAcrossDays(LocalDate today, int days, int totalSales) {
        double[] weights = new double[days];
        double sum = 0.0;
        for (int i = 0; i < days; i++) {
            LocalDate d = today.minusDays(days - i);
            double w = switch (d.getDayOfWeek()) {
                case FRIDAY -> 1.25;
                case SATURDAY -> 1.45;
                case SUNDAY -> 1.15;
                default -> 0.85;
            };
            weights[i] = w;
            sum += w;
        }
        int[] quotas = new int[days];
        int assigned = 0;
        for (int i = 0; i < days; i++) {
            quotas[i] = (int) Math.max(4, Math.round(totalSales * (weights[i] / sum)));
            assigned += quotas[i];
        }
        int diff = totalSales - assigned;
        int idx = 0;
        while (diff != 0) {
            if (diff > 0) {
                quotas[idx % days]++;
                diff--;
            } else if (quotas[idx % days] > 4) {
                quotas[idx % days]--;
                diff++;
            }
            idx++;
        }
        return quotas;
    }

    private static Instant randomBetween(Instant start, Instant end, Random rng) {
        long s = start.getEpochSecond();
        long e = Math.max(s + 1, end.getEpochSecond());
        long pick = s + Math.floorMod(rng.nextLong(), e - s);
        return Instant.ofEpochSecond(pick);
    }

    private static BigDecimal roundNearest50(BigDecimal value) {
        long v = Math.max(50L, Math.round(value.doubleValue() / 50.0) * 50L);
        return BigDecimal.valueOf(v).setScale(4, RoundingMode.HALF_UP);
    }

    private static BigDecimal calcMargin(BigDecimal cost, BigDecimal price) {
        if (cost.compareTo(BigDecimal.ZERO) <= 0) {
            return ZERO4;
        }
        return price.subtract(cost)
                .multiply(BigDecimal.valueOf(100))
                .divide(cost, 4, RoundingMode.HALF_UP);
    }

    private static BigDecimal nz(BigDecimal v) {
        return v != null ? v : BigDecimal.ZERO;
    }

    private void logSummary(String header) {
        Integer elem = jdbc.queryForObject("SELECT COUNT(*) FROM elementos", Integer.class);
        Integer elemImg = jdbc.queryForObject("SELECT COUNT(*) FROM elementos WHERE imagen_url IS NOT NULL", Integer.class);
        Integer prod = jdbc.queryForObject("SELECT COUNT(*) FROM productos", Integer.class);
        Integer jor = jdbc.queryForObject("SELECT COUNT(*) FROM jornadas_comerciales", Integer.class);
        Integer tur = jdbc.queryForObject("SELECT COUNT(*) FROM turnos", Integer.class);
        Integer ven = jdbc.queryForObject("SELECT COUNT(*) FROM ventas", Integer.class);
        Integer cli = jdbc.queryForObject("SELECT COUNT(*) FROM clientes", Integer.class);
        log.info("DemoStressSeedInitializer: {} | elementos={} (con_img={}) | productos={} | jornadas={} | turnos={} | ventas={} | clientes={}",
                header, elem, elemImg, prod, jor, tur, ven, cli);
    }

    private record KioskContext(Long companyId, Long userId, String companyName, int targetSales) {}
    private record EmpSpec(String nombre, String rolOperativo, String pinHash) {}
    private record ClientSeed(List<Long> upToDate, List<Long> debtors, List<Long> suspended) {}
    private record ProductDef(String barcode, String name, String brandCode, String categoryCode, String unitCode, BigDecimal baseCost) {}
    private record ProductRecord(Long id, String name, BigDecimal costo, BigDecimal l1, BigDecimal l2, BigDecimal l3, boolean visible) {}
    private record LineSpec(Long productId, int nroLista, BigDecimal qty, BigDecimal unitPrice, BigDecimal costo, BigDecimal subtotal) {}
    private record SeededLineRef(Long detalleVentaId, Long productId, BigDecimal qty, BigDecimal unitPrice, BigDecimal subtotal) {}
    private record SeededSaleRef(Long ventaId, Long clientId, BigDecimal total, List<SeededLineRef> lines) {}

    private static final class ConfigCache {
        private final Map<String, Map<String, Long>> byHeader;

        private ConfigCache(Map<String, Map<String, Long>> byHeader) {
            this.byHeader = byHeader;
        }

        Long id(String header, String code) {
            Map<String, Long> map = byHeader.get(header);
            if (map == null || !map.containsKey(code)) {
                throw new IllegalStateException("Configuración no encontrada: " + header + "." + code);
            }
            return map.get(code);
        }
    }
}
