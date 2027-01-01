package com.pausa.api.subscriptions.infrastructure.license;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Utilidad de firma Ed25519 para emitir archivos de licencia offline (US-SUS-05).
 * NUNCA embebe ni almacena claves privadas en el repositorio.
 */
public final class OfflineLicenseSigner {

    private OfflineLicenseSigner() {
    }

    public static String signEnvelopeJson(
            OfflineLicensePayload payload,
            PrivateKey privateKey,
            ObjectMapper objectMapper
    ) throws Exception {
        String payloadJson = objectMapper.writeValueAsString(payload);
        String signatureB64 = Base64.getEncoder().encodeToString(
                signBytes(payloadJson.getBytes(StandardCharsets.UTF_8), privateKey)
        );
        Map<String, String> envelope = new LinkedHashMap<>();
        envelope.put("payload", payloadJson);
        envelope.put("signature", signatureB64);
        return objectMapper.writeValueAsString(envelope);
    }

    public static String signCompactToken(
            OfflineLicensePayload payload,
            PrivateKey privateKey,
            ObjectMapper objectMapper
    ) throws Exception {
        byte[] payloadBytes = objectMapper.writeValueAsString(payload).getBytes(StandardCharsets.UTF_8);
        byte[] sigBytes = signBytes(payloadBytes, privateKey);
        Base64.Encoder urlEncoder = Base64.getUrlEncoder().withoutPadding();
        return urlEncoder.encodeToString(payloadBytes) + "." + urlEncoder.encodeToString(sigBytes);
    }

    public static byte[] signBytes(byte[] data, PrivateKey privateKey) throws Exception {
        Signature signature = Signature.getInstance("Ed25519");
        signature.initSign(privateKey);
        signature.update(data);
        return signature.sign();
    }

    public static PrivateKey loadPrivateKeyPkcs8Base64(String pkcs8Base64) throws Exception {
        byte[] decoded = Base64.getDecoder().decode(pkcs8Base64.trim());
        PKCS8EncodedKeySpec keySpec = new PKCS8EncodedKeySpec(decoded);
        return KeyFactory.getInstance("Ed25519").generatePrivate(keySpec);
    }

    /**
     * CLI opcional para emitir una licencia firmada sin commitear la clave privada.
     * Requiere variable de entorno PAUSA_LICENSE_PRIVATE_KEY_BASE64 (PKCS#8 DER en Base64).
     * Uso: java ... OfflineLicenseSigner <payload.json> <output-license.json> [compact]
     */
    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            throw new IllegalArgumentException("Uso: OfflineLicenseSigner <payload.json> <output-file> [compact]");
        }
        String privateKeyB64 = System.getenv("PAUSA_LICENSE_PRIVATE_KEY_BASE64");
        if (privateKeyB64 == null || privateKeyB64.isBlank()) {
            throw new IllegalStateException("Variable de entorno PAUSA_LICENSE_PRIVATE_KEY_BASE64 no definida");
        }

        ObjectMapper mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        PrivateKey privateKey = loadPrivateKeyPkcs8Base64(privateKeyB64);
        OfflineLicensePayload payload = mapper.readValue(Files.readString(Path.of(args[0])), OfflineLicensePayload.class);
        boolean compact = args.length >= 3 && "compact".equalsIgnoreCase(args[2]);

        String output = compact
                ? signCompactToken(payload, privateKey, mapper)
                : signEnvelopeJson(payload, privateKey, mapper);
        Files.writeString(Path.of(args[1]), output, StandardCharsets.UTF_8);
    }
}
