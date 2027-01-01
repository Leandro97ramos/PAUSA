package com.pausa.api.subscriptions.infrastructure.license;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.pausa.api.subscriptions.domain.model.EstadoSuscripcion;
import com.pausa.api.subscriptions.domain.model.Suscripcion;
import com.pausa.api.subscriptions.domain.service.SubscriptionPolicyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class OfflineLicenseValidatorTest {

    private static final Instant NOW = Instant.parse("2026-12-31T12:00:00Z");

    @TempDir
    Path tempDir;

    private ObjectMapper objectMapper;
    private SubscriptionPolicyService policyService;
    private KeyPair keyPair;

    @BeforeEach
    void setUp() throws Exception {
        objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        policyService = new SubscriptionPolicyService();

        KeyPairGenerator kpg = KeyPairGenerator.getInstance("Ed25519");
        keyPair = kpg.generateKeyPair();
    }

    @Test
    void validActiveLicense_returnsActivaWithPlanAndFeatures() throws Exception {
        OfflineLicensePayload payload = new OfflineLicensePayload(
                "Kiosco Central Offline",
                "PRO",
                Map.of(
                        "catalogo_maestro", true,
                        "reportes_bi", true,
                        "caja_fuerte_sheets", true,
                        "ticket_termico", true,
                        "tienda_online", false,
                        "max_empleados", 10,
                        "max_sucursales", 3
                ),
                NOW.plus(30, ChronoUnit.DAYS),
                7,
                NOW.minus(1, ChronoUnit.DAYS)
        );
        Path licenseFile = tempDir.resolve("license.json");
        Files.writeString(licenseFile, OfflineLicenseSigner.signEnvelopeJson(payload, keyPair.getPrivate(), objectMapper));

        OfflineLicenseValidator validator = new OfflineLicenseValidator(
                licenseFile, keyPair.getPublic(), objectMapper, policyService
        );

        Suscripcion sub = validator.loadAndVerify(1L);
        SubscriptionPolicyService.SubscriptionEvaluation eval = validator.validateAt(1L, NOW);

        assertThat(sub.plan().codigo()).isEqualTo("PRO");
        assertThat(eval.estadoEfectivo()).isEqualTo(EstadoSuscripcion.ACTIVA);
        assertThat(eval.soloLectura()).isFalse();
        assertThat(eval.diasRestantes()).isEqualTo(30L);
        assertThat(eval.diasGraciaRestantes()).isEqualTo(0L);
        assertThat(eval.featuresEfectivas())
                .containsEntry("reportes_bi", true)
                .containsEntry("tienda_online", false)
                .containsEntry("max_empleados", 10);
    }

    @Test
    void expiredLicenseWithinDefaultGraceDays_returnsGracia() throws Exception {
        // Sin grace_days explícito -> usa default 7; venció hace 3 días -> 4 días restantes
        OfflineLicensePayload payload = new OfflineLicensePayload(
                "Kiosco En Gracia",
                "PRO",
                Map.of("reportes_bi", true),
                NOW.minus(3, ChronoUnit.DAYS),
                null,
                NOW.minus(33, ChronoUnit.DAYS)
        );
        Path licenseFile = tempDir.resolve("license_grace.json");
        Files.writeString(licenseFile, OfflineLicenseSigner.signEnvelopeJson(payload, keyPair.getPrivate(), objectMapper));

        OfflineLicenseValidator validator = new OfflineLicenseValidator(
                licenseFile, keyPair.getPublic(), objectMapper, policyService
        );

        SubscriptionPolicyService.SubscriptionEvaluation eval = validator.validateAt(1L, NOW);
        assertThat(eval.estadoEfectivo()).isEqualTo(EstadoSuscripcion.GRACIA);
        assertThat(eval.diasRestantes()).isEqualTo(0L);
        assertThat(eval.diasGraciaRestantes()).isEqualTo(4L);
        assertThat(eval.soloLectura()).isFalse();
    }

    @Test
    void expiredLicensePastGraceDays_returnsSuspendidaReadOnly() throws Exception {
        OfflineLicensePayload payload = new OfflineLicensePayload(
                "Kiosco Vencido",
                "PRO",
                Map.of("reportes_bi", true),
                NOW.minus(8, ChronoUnit.DAYS),
                7,
                NOW.minus(38, ChronoUnit.DAYS)
        );
        Path licenseFile = tempDir.resolve("license_expired.json");
        Files.writeString(licenseFile, OfflineLicenseSigner.signEnvelopeJson(payload, keyPair.getPrivate(), objectMapper));

        OfflineLicenseValidator validator = new OfflineLicenseValidator(
                licenseFile, keyPair.getPublic(), objectMapper, policyService
        );

        SubscriptionPolicyService.SubscriptionEvaluation eval = validator.validateAt(1L, NOW);
        assertThat(eval.estadoEfectivo()).isEqualTo(EstadoSuscripcion.SUSPENDIDA);
        assertThat(eval.diasGraciaRestantes()).isEqualTo(0L);
        assertThat(eval.soloLectura()).isTrue();
    }

    @Test
    void tamperedExpiresAtBySingleChar_invalidatesSignatureAndSuspends() throws Exception {
        Instant originalExp = Instant.parse("2027-01-31T12:00:00Z");
        OfflineLicensePayload payload = new OfflineLicensePayload(
                "Kiosco Alterado",
                "PRO",
                Map.of("reportes_bi", true),
                originalExp,
                7,
                NOW
        );
        String signedJson = OfflineLicenseSigner.signEnvelopeJson(payload, keyPair.getPrivate(), objectMapper);
        // Alterar un solo carácter en expires_at (2027 -> 2028)
        JsonNode root = objectMapper.readTree(signedJson);
        String tamperedPayload = root.get("payload").asText().replace("2027-01-31", "2028-01-31");
        String tamperedEnvelope = objectMapper.writeValueAsString(Map.of(
                "payload", tamperedPayload,
                "signature", root.get("signature").asText()
        ));

        Path licenseFile = tempDir.resolve("license_tampered_exp.json");
        Files.writeString(licenseFile, tamperedEnvelope, StandardCharsets.UTF_8);

        OfflineLicenseValidator validator = new OfflineLicenseValidator(
                licenseFile, keyPair.getPublic(), objectMapper, policyService
        );

        Suscripcion sub = validator.loadAndVerify(1L);
        SubscriptionPolicyService.SubscriptionEvaluation eval = validator.validateAt(1L, NOW);
        assertThat(sub.plan().codigo()).isEqualTo(OfflineLicenseValidator.INVALID_PLAN_CODE);
        assertThat(eval.estadoEfectivo()).isEqualTo(EstadoSuscripcion.SUSPENDIDA);
        assertThat(eval.soloLectura()).isTrue();
    }

    @Test
    void tamperedFeaturesBySingleChar_invalidatesSignatureAndSuspends() throws Exception {
        OfflineLicensePayload payload = new OfflineLicensePayload(
                "Kiosco Base",
                "BASE",
                Map.of("tienda_online", false, "max_empleados", 3),
                NOW.plus(30, ChronoUnit.DAYS),
                7,
                NOW
        );
        String signedJson = OfflineLicenseSigner.signEnvelopeJson(payload, keyPair.getPrivate(), objectMapper);
        JsonNode root = objectMapper.readTree(signedJson);
        // Cambiar 3 -> 9 en max_empleados
        String tamperedPayload = root.get("payload").asText().replace("\"max_empleados\":3", "\"max_empleados\":9");
        String tamperedEnvelope = objectMapper.writeValueAsString(Map.of(
                "payload", tamperedPayload,
                "signature", root.get("signature").asText()
        ));

        Path licenseFile = tempDir.resolve("license_tampered_feat.json");
        Files.writeString(licenseFile, tamperedEnvelope, StandardCharsets.UTF_8);

        OfflineLicenseValidator validator = new OfflineLicenseValidator(
                licenseFile, keyPair.getPublic(), objectMapper, policyService
        );

        Suscripcion sub = validator.loadAndVerify(1L);
        assertThat(sub.plan().codigo()).isEqualTo(OfflineLicenseValidator.INVALID_PLAN_CODE);
        assertThat(validator.validateAt(1L, NOW).estadoEfectivo()).isEqualTo(EstadoSuscripcion.SUSPENDIDA);
        assertThat(validator.validateAt(1L, NOW).soloLectura()).isTrue();
    }

    @Test
    void signedWithDifferentPrivateKey_failsVerificationAndSuspends() throws Exception {
        KeyPair attackerKeys = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        OfflineLicensePayload payload = new OfflineLicensePayload(
                "Kiosco Falso",
                "ONLINE",
                Map.of("tienda_online", true),
                NOW.plus(365, ChronoUnit.DAYS),
                7,
                NOW
        );
        Path licenseFile = tempDir.resolve("license_wrong_key.json");
        Files.writeString(licenseFile, OfflineLicenseSigner.signEnvelopeJson(payload, attackerKeys.getPrivate(), objectMapper));

        OfflineLicenseValidator validator = new OfflineLicenseValidator(
                licenseFile, keyPair.getPublic(), objectMapper, policyService
        );

        Suscripcion sub = validator.loadAndVerify(1L);
        assertThat(sub.plan().codigo()).isEqualTo(OfflineLicenseValidator.INVALID_PLAN_CODE);
        assertThat(validator.validateAt(1L, NOW).soloLectura()).isTrue();
    }

    @Test
    void missingLicenseFile_doesNotCrashAndEntersSuspendedReadOnlyMode() {
        Path missingFile = tempDir.resolve("does_not_exist.json");
        OfflineLicenseValidator validator = new OfflineLicenseValidator(
                missingFile, keyPair.getPublic(), objectMapper, policyService
        );

        Suscripcion sub = validator.loadAndVerify(1L);
        SubscriptionPolicyService.SubscriptionEvaluation eval = validator.validateAt(1L, NOW);
        assertThat(sub.plan().codigo()).isEqualTo(OfflineLicenseValidator.INVALID_PLAN_CODE);
        assertThat(eval.estadoEfectivo()).isEqualTo(EstadoSuscripcion.SUSPENDIDA);
        assertThat(eval.soloLectura()).isTrue();
    }

    @Test
    void compactTokenFormat_acceptsValidAndRejectsTampered() throws Exception {
        OfflineLicensePayload payload = new OfflineLicensePayload(
                "Kiosco Token",
                "ONLINE",
                Map.of("tienda_online", true, "max_empleados", 20),
                NOW.plus(15, ChronoUnit.DAYS),
                7,
                NOW
        );
        String token = OfflineLicenseSigner.signCompactToken(payload, keyPair.getPrivate(), objectMapper);
        Path validFile = tempDir.resolve("license.lic");
        Files.writeString(validFile, token, StandardCharsets.UTF_8);

        OfflineLicenseValidator validValidator = new OfflineLicenseValidator(
                validFile, keyPair.getPublic(), objectMapper, policyService
        );
        SubscriptionPolicyService.SubscriptionEvaluation eval = validValidator.validateAt(1L, NOW);
        assertThat(eval.estadoEfectivo()).isEqualTo(EstadoSuscripcion.ACTIVA);
        assertThat(eval.featuresEfectivas()).containsEntry("tienda_online", true);

        // Alterar payload en 1 carácter dentro del token compacto
        String[] parts = token.split("\\.");
        String originalPayloadJson = new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8);
        String alteredPayloadJson = originalPayloadJson.replace("ONLINE", "PRO   ");
        String alteredB64 = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(alteredPayloadJson.getBytes(StandardCharsets.UTF_8));
        Path tamperedFile = tempDir.resolve("license_tampered.lic");
        Files.writeString(tamperedFile, alteredB64 + "." + parts[1], StandardCharsets.UTF_8);

        OfflineLicenseValidator tamperedValidator = new OfflineLicenseValidator(
                tamperedFile, keyPair.getPublic(), objectMapper, policyService
        );
        assertThat(tamperedValidator.validateAt(1L, NOW).estadoEfectivo()).isEqualTo(EstadoSuscripcion.SUSPENDIDA);
        assertThat(tamperedValidator.validateAt(1L, NOW).soloLectura()).isTrue();
    }
}
