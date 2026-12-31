package com.pausa.api.auth.infrastructure.config;

import com.pausa.api.auth.domain.model.UserAccount;
import com.pausa.api.auth.domain.port.out.UserRepositoryPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * Bootstrapper idempotente opcional para crear la cuenta privada SUPER_ADMIN únicamente
 * cuando se definen PAUSA_SUPER_ADMIN_EMAIL y PAUSA_SUPER_ADMIN_PASSWORD por entorno.
 * Nunca crea cuentas por defecto ni expone registro público (RN-SUS-04).
 */
@Component
@Order(10)
public class SuperAdminBootstrapInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SuperAdminBootstrapInitializer.class);

    private final UserRepositoryPort userRepository;
    private final PasswordEncoder passwordEncoder;
    private final NamedParameterJdbcTemplate jdbc;
    private final String superAdminEmail;
    private final String superAdminPassword;

    public SuperAdminBootstrapInitializer(
            UserRepositoryPort userRepository,
            PasswordEncoder passwordEncoder,
            NamedParameterJdbcTemplate jdbc,
            @Value("${PAUSA_SUPER_ADMIN_EMAIL:${pausa.super-admin.email:}}") String superAdminEmail,
            @Value("${PAUSA_SUPER_ADMIN_PASSWORD:${pausa.super-admin.password:}}") String superAdminPassword
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jdbc = jdbc;
        this.superAdminEmail = superAdminEmail;
        this.superAdminPassword = superAdminPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (superAdminEmail == null || superAdminEmail.isBlank()
                || superAdminPassword == null || superAdminPassword.isBlank()) {
            return;
        }

        String normalizedEmail = superAdminEmail.trim().toLowerCase();
        boolean alreadyExists = userRepository.findByEmail(normalizedEmail).isPresent()
                || userRepository.findByUsername(normalizedEmail).isPresent();
        if (alreadyExists) {
            return;
        }

        List<Long> companyIds = jdbc.queryForList(
                "SELECT id FROM companies ORDER BY id ASC LIMIT 1",
                Map.of(),
                Long.class
        );
        if (companyIds.isEmpty()) {
            log.warn("SuperAdminBootstrapInitializer: no existe ninguna fila en companies para asociar SUPER_ADMIN");
            return;
        }

        String passwordHash = passwordEncoder.encode(superAdminPassword);
        userRepository.save(new UserAccount(
                null,
                companyIds.get(0),
                "Super Admin PAUSA",
                normalizedEmail,
                normalizedEmail,
                passwordHash,
                null,
                "SUPER_ADMIN",
                true
        ));
        log.info("SuperAdminBootstrapInitializer: cuenta SUPER_ADMIN inicializada para '{}'", normalizedEmail);
    }
}
