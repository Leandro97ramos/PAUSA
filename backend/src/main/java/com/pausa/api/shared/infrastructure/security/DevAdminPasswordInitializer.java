package com.pausa.api.shared.infrastructure.security;

import com.pausa.api.shared.infrastructure.persistence.UserJpaRepository;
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
 * Inicializador exclusivo de perfil dev: reemplaza el placeholder BCrypt de V2__seed_minimo.sql
 * para el usuario 'admin' sin modificar los scripts de Flyway.
 */
@Component
@Profile("dev")
public class DevAdminPasswordInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevAdminPasswordInitializer.class);
    static final String SEED_PLACEHOLDER = "$2a$10$REEMPLAZAR_CON_HASH_BCRYPT_REAL";

    private final UserJpaRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminDevPassword;

    public DevAdminPasswordInitializer(
            UserJpaRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${ADMIN_DEV_PASSWORD:admin123}") String adminDevPassword
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminDevPassword = adminDevPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        userRepository.findByUsernameAndVisibleTrue("admin").ifPresent(admin -> {
            if (SEED_PLACEHOLDER.equals(admin.getPasswordHash())) {
                admin.setPasswordHash(passwordEncoder.encode(adminDevPassword));
                userRepository.save(admin);
                log.info("[DEV] Password hash inicializado con BCrypt para usuario 'admin'.");
            }
        });
    }
}
