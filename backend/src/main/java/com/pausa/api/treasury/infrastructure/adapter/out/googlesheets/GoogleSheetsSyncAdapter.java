package com.pausa.api.treasury.infrastructure.adapter.out.googlesheets;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.pausa.api.config.domain.port.out.ConfigLookupPort;
import com.pausa.api.treasury.domain.port.out.SafeBoxExternalSyncPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriUtils;

import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Adaptador OAuth2 hacia Google Sheets REST API v4 con verificación de idempotencia por retiro_id (RN-CAJ-05).
 * Todas las credenciales se inyectan exclusivamente por variables de entorno (.env.example).
 */
@Component
@EnableConfigurationProperties(GoogleSheetsProperties.class)
public class GoogleSheetsSyncAdapter implements SafeBoxExternalSyncPort {

    private static final Logger log = LoggerFactory.getLogger(GoogleSheetsSyncAdapter.class);
    private static final String HEADER_PARAMETROS_SISTEMA = "PARAMETROS_SISTEMA";
    private static final String PARAM_SPREADSHEET_ID = "SAFE_BOX_SPREADSHEET_ID";

    private final GoogleSheetsProperties properties;
    private final ConfigLookupPort configLookupPort;
    private final RestClient restClient;

    private volatile String cachedAccessToken;
    private volatile Instant tokenExpiresAt = Instant.EPOCH;

    public GoogleSheetsSyncAdapter(
            GoogleSheetsProperties properties,
            ConfigLookupPort configLookupPort,
            RestClient.Builder restClientBuilder
    ) {
        this.properties = properties;
        this.configLookupPort = configLookupPort;
        this.restClient = restClientBuilder.build();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record OAuthTokenResponse(
            @JsonProperty("access_token") String accessToken,
            @JsonProperty("expires_in") Long expiresIn
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record SheetValuesResponse(
            @JsonProperty("values") List<List<Object>> values
    ) {
    }

    @Override
    public boolean isConfigured(Long companyId) {
        return properties.enabled()
                && notBlank(properties.clientId())
                && notBlank(properties.clientSecret())
                && notBlank(properties.refreshToken())
                && notBlank(resolveSpreadsheetId(companyId));
    }

    @Override
    public SyncAttempt syncWithdrawal(WithdrawalSyncPayload payload) {
        if (!isConfigured(payload.companyId())) {
            return new SyncAttempt(
                    SyncOutcome.NOT_CONFIGURED,
                    "Google Sheets OAuth2 deshabilitado o sin credenciales configuradas"
            );
        }

        String spreadsheetId = resolveSpreadsheetId(payload.companyId());
        String idempotencyKey = String.valueOf(payload.retiroId());

        try {
            String accessToken = obtainAccessToken();

            // 1) RN-CAJ-05 / US-SAF-04: Consultar columna A (retiro_id) antes de insertar para evitar duplicados
            if (isAlreadyWrittenInSheet(spreadsheetId, accessToken, idempotencyKey)) {
                log.info("Retiro #{} ya presente en Google Sheets (idempotente)", idempotencyKey);
                return new SyncAttempt(
                        SyncOutcome.ALREADY_PRESENT_IDEMPOTENT,
                        "Retiro #" + idempotencyKey + " ya existía en Google Sheets"
                );
            }

            // 2) Insertar fila nueva con retiro_id en la primera columna
            appendRowToSheet(spreadsheetId, accessToken, payload, idempotencyKey);
            return new SyncAttempt(SyncOutcome.SYNCED, "Sincronizado correctamente en Google Sheets");
        } catch (OAuthAuthorizationException authEx) {
            invalidateCachedToken();
            log.warn("Error OAuth2 al sincronizar retiro #{}: {}", idempotencyKey, authEx.getMessage());
            return new SyncAttempt(SyncOutcome.AUTH_ERROR, authEx.getMessage());
        } catch (HttpClientErrorException clientEx) {
            HttpStatusCode status = clientEx.getStatusCode();
            if (status.value() == 401 || status.value() == 403) {
                invalidateCachedToken();
                return new SyncAttempt(
                        SyncOutcome.AUTH_ERROR,
                        "Google Sheets rechazó credenciales/permisos (" + status.value() + ")"
                );
            }
            return new SyncAttempt(
                    SyncOutcome.TRANSIENT_ERROR,
                    "Error HTTP " + status.value() + " al comunicar con Google Sheets"
            );
        } catch (RestClientException ex) {
            log.warn("Fallo de red sincronizando retiro #{}: {}", idempotencyKey, ex.getMessage());
            return new SyncAttempt(SyncOutcome.TRANSIENT_ERROR, ex.getMessage());
        }
    }

    private synchronized String obtainAccessToken() {
        if (cachedAccessToken != null && Instant.now().isBefore(tokenExpiresAt)) {
            return cachedAccessToken;
        }

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", properties.clientId().trim());
        form.add("client_secret", properties.clientSecret().trim());
        form.add("refresh_token", properties.refreshToken().trim());
        form.add("grant_type", "refresh_token");

        try {
            OAuthTokenResponse response = restClient.post()
                    .uri(properties.tokenUri())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(OAuthTokenResponse.class);

            if (response == null || !notBlank(response.accessToken())) {
                throw new OAuthAuthorizationException("Respuesta OAuth2 sin access_token");
            }

            long ttlSeconds = response.expiresIn() != null ? Math.max(30L, response.expiresIn() - 60L) : 3000L;
            this.cachedAccessToken = response.accessToken();
            this.tokenExpiresAt = Instant.now().plusSeconds(ttlSeconds);
            return this.cachedAccessToken;
        } catch (HttpClientErrorException ex) {
            int code = ex.getStatusCode().value();
            if (code == 400 || code == 401 || code == 403) {
                throw new OAuthAuthorizationException("Credenciales OAuth2 inválidas o expiradas (" + code + ")");
            }
            throw ex;
        }
    }

    private boolean isAlreadyWrittenInSheet(String spreadsheetId, String accessToken, String idempotencyKey) {
        String idColumnRange = extractIdColumnRange(properties.sheetRange());
        String encodedRange = UriUtils.encodePathSegment(idColumnRange, StandardCharsets.UTF_8);
        String url = trimTrailingSlash(properties.sheetsApiBaseUrl())
                + "/v4/spreadsheets/" + UriUtils.encodePathSegment(spreadsheetId, StandardCharsets.UTF_8)
                + "/values/" + encodedRange;

        SheetValuesResponse valuesResponse = restClient.get()
                .uri(url)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .body(SheetValuesResponse.class);

        if (valuesResponse == null || valuesResponse.values() == null) {
            return false;
        }

        for (List<Object> row : valuesResponse.values()) {
            if (row != null && !row.isEmpty() && row.get(0) != null) {
                String cell = String.valueOf(row.get(0)).trim();
                if (idempotencyKey.equals(cell)) {
                    return true;
                }
            }
        }
        return false;
    }

    private void appendRowToSheet(
            String spreadsheetId,
            String accessToken,
            WithdrawalSyncPayload payload,
            String idempotencyKey
    ) {
        String encodedRange = UriUtils.encodePathSegment(properties.sheetRange(), StandardCharsets.UTF_8);
        String url = trimTrailingSlash(properties.sheetsApiBaseUrl())
                + "/v4/spreadsheets/" + UriUtils.encodePathSegment(spreadsheetId, StandardCharsets.UTF_8)
                + "/values/" + encodedRange
                + ":append?valueInputOption=USER_ENTERED&insertDataOption=INSERT_ROWS";

        List<Object> row = List.of(
                idempotencyKey,
                String.valueOf(payload.companyId()),
                String.valueOf(payload.cajaSesionId()),
                String.valueOf(payload.userId()),
                payload.monto().setScale(2, RoundingMode.HALF_UP).toPlainString(),
                payload.fechaRetiro() != null ? payload.fechaRetiro().toString() : Instant.now().toString(),
                payload.observaciones() != null ? payload.observaciones() : ""
        );

        restClient.post()
                .uri(url)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("values", List.of(row)))
                .retrieve()
                .toBodilessEntity();
    }

    private String resolveSpreadsheetId(Long companyId) {
        if (notBlank(properties.spreadsheetId())) {
            return properties.spreadsheetId().trim();
        }
        return configLookupPort
                .findDetailByHeaderAndCode(HEADER_PARAMETROS_SISTEMA, PARAM_SPREADSHEET_ID, companyId)
                .map(ConfigLookupPort.ConfigDetailSummary::attribute)
                .map(attr -> attr != null ? attr.get("spreadsheet_id") : null)
                .map(String::valueOf)
                .map(String::trim)
                .filter(GoogleSheetsSyncAdapter::notBlank)
                .orElse("");
    }

    private void invalidateCachedToken() {
        this.cachedAccessToken = null;
        this.tokenExpiresAt = Instant.EPOCH;
    }

    static String extractIdColumnRange(String fullRange) {
        if (fullRange == null || fullRange.isBlank()) {
            return "A:A";
        }
        int bang = fullRange.indexOf('!');
        if (bang > 0) {
            return fullRange.substring(0, bang) + "!A:A";
        }
        return "A:A";
    }

    private static String trimTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    private static final class OAuthAuthorizationException extends RuntimeException {
        OAuthAuthorizationException(String message) {
            super(message);
        }
    }
}
