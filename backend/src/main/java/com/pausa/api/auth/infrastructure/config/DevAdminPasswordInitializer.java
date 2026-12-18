package com.pausa.api.auth.infrastructure.config;

import com.pausa.api.auth.domain.port.out.UserRepositoryPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Inicializador exclusivo de entorno dev para reemplazar el hash placeholder de V2__seed_minimo.sql
 * sin alterar los scripts inmutables de Flyway.
 */
@Component
@Profile("dev")
public class DevAdminPasswordInitializer implements ApplicationRunner {

    public static final String PLACEHOLDER_HASH = "$2a$10$REEMPLAZAR_CON_HASH_BCRYPT_REAL";
    private static final Logger log = LoggerFactory.getLogger(DevAdminPasswordInitializer.class);

    private final UserRepositoryPort userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String devAdminPassword;

    public DevAdminPasswordInitializer(
            UserRepositoryPort userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${ADMIN_DEV_PASSWORD:admin123}") String devAdminPassword
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.devAdminPassword = devAdminPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        userRepository.findByUsername("admin").ifPresent(admin -> {
            if (PLACEHOLDER_HASH.equals(admin.passwordHash())) {
                String encoded = passwordEncoder.encode(devAdminPassword);
                userRepository.updatePasswordHash(admin.id(), encoded);
                log.info("DevAdminPasswordInitializer: hash BCrypt inicializado para el usuario 'admin'");
            }
        });
    }
}
