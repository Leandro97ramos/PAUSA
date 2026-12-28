package com.pausa.api.auth.infrastructure.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Inicializador exclusivo de entorno dev para disponer de una segunda sucursal de prueba
 * ('PAUSA Kiosco 2', usuario 'admin2') sin alterar las migraciones inmutables V1..V5.
 */
@Component
@Profile("dev")
@Order(2)
public class DevKiosco2SeedInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevKiosco2SeedInitializer.class);
    private static final String COMPANY_NAME = "PAUSA Kiosco 2";
    private static final String USERNAME = "admin2";
    private static final String OPERATOR_NAME = "Administrador Kiosco 2";

    private final NamedParameterJdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final String devPassword;

    public DevKiosco2SeedInitializer(
            NamedParameterJdbcTemplate jdbc,
            PasswordEncoder passwordEncoder,
            @Value("${ADMIN2_DEV_PASSWORD:${ADMIN_DEV_PASSWORD:admin123}}") String devPassword
    ) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        this.devPassword = devPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        List<Long> existingCompanies = jdbc.queryForList(
                "SELECT id FROM companies WHERE nombre = :nombre ORDER BY id ASC LIMIT 1",
                new MapSqlParameterSource("nombre", COMPANY_NAME),
                Long.class
        );

        Long kiosco2Id;
        if (existingCompanies.isEmpty()) {
            kiosco2Id = jdbc.queryForObject(
                    "INSERT INTO companies (nombre, direccion, activo) "
                            + "VALUES (:nombre, 'Sucursal 2 (Dev)', TRUE) RETURNING id",
                    new MapSqlParameterSource("nombre", COMPANY_NAME),
                    Long.class
            );
        } else {
            kiosco2Id = existingCompanies.get(0);
        }

        Integer existingUser = jdbc.queryForObject(
                "SELECT COUNT(*) FROM usuarios WHERE LOWER(username) = :username",
                new MapSqlParameterSource("username", USERNAME),
                Integer.class
        );
        if (existingUser == null || existingUser == 0) {
            jdbc.update(
                    "INSERT INTO usuarios (company_id, nombre, username, email, password_hash, rol, visible) "
                            + "VALUES (:companyId, :nombre, :username, :email, :passwordHash, 'ADMIN', TRUE)",
                    new MapSqlParameterSource()
                            .addValue("companyId", kiosco2Id)
                            .addValue("nombre", OPERATOR_NAME)
                            .addValue("username", USERNAME)
                            .addValue("email", "admin2@pausa.local")
                            .addValue("passwordHash", passwordEncoder.encode(devPassword))
            );
        }

        jdbc.update(
                "INSERT INTO empleados (company_id, nombre, rol_operativo, visible) "
                        + "VALUES (:companyId, :nombre, 'ADMIN', TRUE) "
                        + "ON CONFLICT (company_id, LOWER(TRIM(nombre))) WHERE visible = TRUE DO NOTHING",
                new MapSqlParameterSource()
                        .addValue("companyId", kiosco2Id)
                        .addValue("nombre", OPERATOR_NAME)
        );

        log.info("DevKiosco2SeedInitializer: '{}' (company_id={}) listo para pruebas locales con usuario '{}'",
                COMPANY_NAME, kiosco2Id, USERNAME);
    }
}
