package com.pausa.api.subscriptions.infrastructure.license;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pausa.api.subscriptions.domain.model.EstadoSuscripcion;
import com.pausa.api.subscriptions.domain.model.Plan;
import com.pausa.api.subscriptions.domain.model.Suscripcion;
import com.pausa.api.subscriptions.domain.port.out.SubscriptionSourcePort;
import com.pausa.api.subscriptions.domain.service.SubscriptionPolicyService;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;

/**
 * Validador criptográfico de licencia local offline firmada con Ed25519 (US-SUS-05, RN-SUS-06).
 * Solo se activa cuando pausa.deployment.mode=LOCAL.
 * Si el archivo falta, es ilegible o la firma es inválida, nunca impide arrancar:
 * degrada inmediatamente a modo solo lectura (SUSPENDIDA / SUBSCRIPTION_SUSPENDED).
 */
@Component
@ConditionalOnProperty(name = "pausa.deployment.mode", havingValue = "LOCAL")
public class OfflineLicenseValidator implements SubscriptionSourcePort {

    private static final Logger log = LoggerFactory.getLogger(OfflineLicenseValidator.class);

    public static final String INVALID_PLAN_CODE = "SIN_LICENCIA";
    public static final String INVALID_PLAN_NAME = "Licencia Inválida / Faltante";

    private final Path licensePath;
    private final ObjectMapper objectMapper;
    private final SubscriptionPolicyService policyService;
    private final PublicKey publicKey;
    private final String keyLoadError;

    @Autowired
    public OfflineLicenseValidator(
            ObjectMapper objectMapper,
            ResourceLoader resourceLoader,
            SubscriptionPolicyService policyService,
            @Value("${pausa.license.file-path:./license.json}") String licenseFilePath,
            @Value("${pausa.license.public-key-resource:classpath:license/pausa_license_public.pem}") String publicKeyResource,
            @Value("${pausa.license.public-key-base64:}") String publicKeyBase64
    ) {
        this.licensePath = Path.of(licenseFilePath);
        this.objectMapper = objectMapper;
        this.policyService = policyService;

        PublicKey loadedKey = null;
        String error = null;
        try {
            if (publicKeyBase64 != null && !publicKeyBase64.isBlank()) {
                loadedKey = parsePublicKeyBytes(Base64.getDecoder().decode(publicKeyBase64.trim()));
            } else {
                Resource resource = resourceLoader.getResource(publicKeyResource);
                if (!resource.exists()) {
                    throw new IllegalStateException("Recurso de clave pública no encontrado: " + publicKeyResource);
                }
                String pem = resource.getContentAsString(StandardCharsets.UTF_8);
                loadedKey = parsePublicKeyPem(pem);
            }
        } catch (Exception ex) {
            error = "No se pudo cargar la clave pública Ed25519: " + ex.getMessage();
            log.error(error, ex);
        }
        this.publicKey = loadedKey;
        this.keyLoadError = error;
    }

    /**
     * Constructor directo para pruebas unitarias con par de claves Ed25519 generado en memoria.
     */
    OfflineLicenseValidator(
            Path licensePath,
            PublicKey publicKey,
            ObjectMapper objectMapper,
            SubscriptionPolicyService policyService
    ) {
        this.licensePath = licensePath;
        this.publicKey = publicKey;
        this.objectMapper = objectMapper;
        this.policyService = policyService;
        this.keyLoadError = publicKey == null ? "Clave pública Ed25519 nula" : null;
    }

    @PostConstruct
    void logInitialStatus() {
        Instant now = Instant.now();
        Suscripcion sub = loadAndVerify(1L);
        SubscriptionPolicyService.SubscriptionEvaluation eval = policyService.evaluate(sub, now);
        if (INVALID_PLAN_CODE.equals(sub.plan().codigo())) {
            log.error("PAUSA LOCAL: sistema iniciado en modo SOLO LECTURA por licencia inválida o faltante ({}).", licensePath);
        } else if (eval.estadoEfectivo() == EstadoSuscripcion.GRACIA) {
            log.warn("PAUSA LOCAL: licencia vencida en período de GRACIA ({} días restantes). Plan: {}.",
                    eval.diasGraciaRestantes(), sub.plan().codigo());
        } else if (eval.estadoEfectivo() == EstadoSuscripcion.SUSPENDIDA) {
            log.error("PAUSA LOCAL: licencia vencida fuera del período de gracia. Modo SOLO LECTURA.");
        } else {
            log.info("PAUSA LOCAL: licencia Ed25519 válida. Plan: {}, vence: {} ({} días restantes).",
                    sub.plan().codigo(), sub.fechaVencimiento(), eval.diasRestantes());
        }
    }

    @Override
    public Optional<Suscripcion> resolveForCompany(Long companyId) {
        return Optional.of(loadAndVerify(companyId));
    }

    public SubscriptionPolicyService.SubscriptionEvaluation validateAt(Long companyId, Instant now) {
        Suscripcion suscripcion = loadAndVerify(companyId);
        return policyService.evaluate(suscripcion, now);
    }

    public Suscripcion loadAndVerify(Long companyId) {
        if (publicKey == null) {
            return suspendedInvalidSubscription(companyId, keyLoadError != null ? keyLoadError : "Clave pública inválida");
        }
        if (licensePath == null || !Files.exists(licensePath) || !Files.isRegularFile(licensePath)) {
            return suspendedInvalidSubscription(companyId, "Archivo de licencia no encontrado en " + licensePath);
        }

        String rawContent;
        try {
            rawContent = Files.readString(licensePath, StandardCharsets.UTF_8).trim();
        } catch (Exception ex) {
            return suspendedInvalidSubscription(companyId, "No se pudo leer el archivo de licencia: " + ex.getMessage());
        }

        if (rawContent.isEmpty()) {
            return suspendedInvalidSubscription(companyId, "El archivo de licencia está vacío");
        }

        try {
            SignedContent signed = extractSignedContent(rawContent);
            if (!verifyEd25519(signed.payloadBytes(), signed.signatureBytes(), publicKey)) {
                return suspendedInvalidSubscription(companyId, "Firma Ed25519 inválida o payload alterado");
            }

            OfflineLicensePayload payload = objectMapper.readValue(signed.payloadBytes(), OfflineLicensePayload.class);
            if (payload.company_name() == null || payload.company_name().isBlank()
                    || payload.plan_codigo() == null || payload.plan_codigo().isBlank()
                    || payload.expires_at() == null) {
                return suspendedInvalidSubscription(companyId, "Payload de licencia incompleto (faltan campos obligatorios)");
            }

            int graceDays = payload.effectiveGraceDays();
            if (graceDays < 0) {
                return suspendedInvalidSubscription(companyId, "grace_days negativo en archivo de licencia");
            }

            Instant issuedAt = payload.issued_at() != null
                    ? payload.issued_at()
                    : payload.expires_at().minus(30, ChronoUnit.DAYS);

            String normalizedPlanCode = payload.plan_codigo().trim().toUpperCase();
            Plan plan = new Plan(
                    0L,
                    normalizedPlanCode,
                    "PAUSA " + normalizedPlanCode,
                    "Licencia offline para " + payload.company_name().trim(),
                    BigDecimal.ZERO,
                    payload.features() != null ? payload.features() : Map.of(),
                    true,
                    issuedAt,
                    issuedAt
            );

            return new Suscripcion(
                    0L,
                    companyId,
                    0L,
                    plan,
                    EstadoSuscripcion.ACTIVA,
                    issuedAt,
                    payload.expires_at(),
                    graceDays,
                    Map.of(),
                    issuedAt
            );
        } catch (Exception ex) {
            return suspendedInvalidSubscription(companyId, "Error validando licencia offline: " + ex.getMessage());
        }
    }

    private SignedContent extractSignedContent(String rawContent) throws Exception {
        if (rawContent.startsWith("{")) {
            JsonNode root = objectMapper.readTree(rawContent);
            JsonNode payloadNode = root.get("payload");
            JsonNode sigNode = root.get("signature");
            if (payloadNode == null || sigNode == null || !payloadNode.isTextual() || !sigNode.isTextual()) {
                throw new IllegalArgumentException("Formato JSON envelope inválido: se esperan campos textuales 'payload' y 'signature'");
            }
            byte[] payloadBytes = payloadNode.asText().getBytes(StandardCharsets.UTF_8);
            byte[] signatureBytes = Base64.getDecoder().decode(sigNode.asText().trim());
            return new SignedContent(payloadBytes, signatureBytes);
        }

        String[] parts = rawContent.split("\\.");
        if (parts.length != 2) {
            throw new IllegalArgumentException("Formato de token de licencia inválido");
        }
        Base64.Decoder urlDecoder = Base64.getUrlDecoder();
        return new SignedContent(urlDecoder.decode(parts[0]), urlDecoder.decode(parts[1]));
    }

    private boolean verifyEd25519(byte[] payloadBytes, byte[] signatureBytes, PublicKey key) {
        try {
            Signature signature = Signature.getInstance("Ed25519");
            signature.initVerify(key);
            signature.update(payloadBytes);
            return signature.verify(signatureBytes);
        } catch (Exception ex) {
            log.error("Error criptográfico verificando firma Ed25519: {}", ex.getMessage());
            return false;
        }
    }

    private Suscripcion suspendedInvalidSubscription(Long companyId, String reason) {
        log.error("Licencia offline inválida (company_id={}): {}. Se activa modo SOLO LECTURA (SUBSCRIPTION_SUSPENDED).",
                companyId, reason);
        Plan invalidPlan = new Plan(
                0L,
                INVALID_PLAN_CODE,
                INVALID_PLAN_NAME,
                reason,
                BigDecimal.ZERO,
                Map.of(),
                false,
                Instant.EPOCH,
                Instant.EPOCH
        );
        return new Suscripcion(
                0L,
                companyId,
                0L,
                invalidPlan,
                EstadoSuscripcion.SUSPENDIDA,
                Instant.EPOCH,
                Instant.EPOCH,
                0,
                Map.of(),
                Instant.EPOCH
        );
    }

    public static PublicKey parsePublicKeyPem(String pem) throws Exception {
        String normalized = pem
                .replace("-----BEGIN PUBLIC KEY-----", "")
                .replace("-----END PUBLIC KEY-----", "")
                .replaceAll("\\s+", "");
        return parsePublicKeyBytes(Base64.getDecoder().decode(normalized));
    }

    private static PublicKey parsePublicKeyBytes(byte[] derBytes) throws Exception {
        X509EncodedKeySpec spec = new X509EncodedKeySpec(derBytes);
        return KeyFactory.getInstance("Ed25519").generatePublic(spec);
    }

    private record SignedContent(byte[] payloadBytes, byte[] signatureBytes) {
    }
}
