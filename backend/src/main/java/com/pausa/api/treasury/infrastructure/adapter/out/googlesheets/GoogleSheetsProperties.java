package com.pausa.api.treasury.infrastructure.adapter.out.googlesheets;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "pausa.safebox.google-sheets")
public record GoogleSheetsProperties(
        boolean enabled,
        String clientId,
        String clientSecret,
        String refreshToken,
        String spreadsheetId,
        String sheetRange,
        String tokenUri,
        String sheetsApiBaseUrl,
        int maxRetries,
        long syncIntervalMs
) {
    public GoogleSheetsProperties {
        if (sheetRange == null || sheetRange.isBlank()) {
            sheetRange = "CajaFuerte!A:G";
        }
        if (tokenUri == null || tokenUri.isBlank()) {
            tokenUri = "https://oauth2.googleapis.com/token";
        }
        if (sheetsApiBaseUrl == null || sheetsApiBaseUrl.isBlank()) {
            sheetsApiBaseUrl = "https://sheets.googleapis.com";
        }
        if (maxRetries <= 0) {
            maxRetries = 5;
        }
        if (syncIntervalMs <= 0) {
            syncIntervalMs = 60_000L;
        }
    }
}
