package com.pausa.api.treasury.infrastructure.adapter.out.googlesheets;

import com.pausa.api.config.domain.port.out.ConfigLookupPort;
import com.pausa.api.treasury.domain.port.out.SafeBoxExternalSyncPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@ExtendWith(MockitoExtension.class)
class GoogleSheetsSyncAdapterTest {

    @Mock
    private ConfigLookupPort configLookupPort;

    @Test
    void shouldEnforce_RN_CAJ_05_skipDuplicateAppendWhenRetiroIdAlreadyPresentInColumnA() {
        GoogleSheetsProperties props = new GoogleSheetsProperties(
                true,
                "client-id-test",
                "client-secret-test",
                "refresh-token-test",
                "sheet-123",
                "CajaFuerte!A:G",
                "https://oauth2.test.local/token",
                "https://sheets.test.local",
                5,
                60_000L
        );

        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        GoogleSheetsSyncAdapter adapter = new GoogleSheetsSyncAdapter(props, configLookupPort, builder);

        // 1) Token OAuth2
        server.expect(requestTo("https://oauth2.test.local/token"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"access_token\":\"ya29.test\",\"expires_in\":3600}", MediaType.APPLICATION_JSON));

        // 2) Consulta columna A devuelve que retiro_id = 42 YA EXISTE -> NO debe hacer POST :append
        server.expect(requestTo("https://sheets.test.local/v4/spreadsheets/sheet-123/values/CajaFuerte!A:A"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"values\":[[\"retiro_id\"],[\"41\"],[\"42\"]]}", MediaType.APPLICATION_JSON));

        var result = adapter.syncWithdrawal(new SafeBoxExternalSyncPort.WithdrawalSyncPayload(
                42L, 1L, 205L, 1L, new BigDecimal("50000.00"), Instant.now(), "Retiro duplicado por timeout previo"
        ));

        assertThat(result.outcome()).isEqualTo(SafeBoxExternalSyncPort.SyncOutcome.ALREADY_PRESENT_IDEMPOTENT);
        server.verify();
    }

    @Test
    void shouldAppendNewRowWhenRetiroIdNotPresentInColumnA() {
        GoogleSheetsProperties props = new GoogleSheetsProperties(
                true,
                "client-id-test",
                "client-secret-test",
                "refresh-token-test",
                "sheet-123",
                "CajaFuerte!A:G",
                "https://oauth2.test.local/token",
                "https://sheets.test.local",
                5,
                60_000L
        );

        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        GoogleSheetsSyncAdapter adapter = new GoogleSheetsSyncAdapter(props, configLookupPort, builder);

        server.expect(requestTo("https://oauth2.test.local/token"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"access_token\":\"ya29.test\",\"expires_in\":3600}", MediaType.APPLICATION_JSON));

        server.expect(requestTo("https://sheets.test.local/v4/spreadsheets/sheet-123/values/CajaFuerte!A:A"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"values\":[[\"retiro_id\"],[\"41\"]]}", MediaType.APPLICATION_JSON));

        server.expect(requestTo("https://sheets.test.local/v4/spreadsheets/sheet-123/values/CajaFuerte!A:G:append?valueInputOption=USER_ENTERED&insertDataOption=INSERT_ROWS"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        var result = adapter.syncWithdrawal(new SafeBoxExternalSyncPort.WithdrawalSyncPayload(
                43L, 1L, 205L, 1L, new BigDecimal("50000.00"), Instant.now(), "Retiro nuevo"
        ));

        assertThat(result.outcome()).isEqualTo(SafeBoxExternalSyncPort.SyncOutcome.SYNCED);
        server.verify();
    }
}
