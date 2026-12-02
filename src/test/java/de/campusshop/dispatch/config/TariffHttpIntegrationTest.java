package de.campusshop.dispatch.config;

import de.campusshop.dispatch.client.RestTariffClient;
import de.campusshop.dispatch.mapper.ManifestMapper;
import de.campusshop.dispatch.model.Tariff;
import de.campusshop.dispatch.support.ControlledTariffServer;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.web.client.RestClient;
import java.math.BigDecimal;
import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("C1/C3 — Real tariff HTTP and mapper integration")
class TariffHttpIntegrationTest {
    private ControlledTariffServer server;
    private RestTariffClient client;

    @BeforeEach
    void setUp() {
        server = new ControlledTariffServer();
        var rest = new TariffClientConfig().tariffRestClient(RestClient.builder(),
                new TariffServiceProperties("rest", server.baseUrl(), 250));
        client = new RestTariffClient(rest, new ManifestMapper());
    }

    @AfterEach
    void closeServer() {
        server.close();
    }

    @Test
    void mapsTheTariffReceivedOverAnActualSocket() {
        assertThat(client.findTariff("TRF-1")).contains(new Tariff(
                "TRF-1", "Controlled service", new BigDecimal("4.50"),
                new BigDecimal("1.20"), new BigDecimal("0.10")));
        assertThat(server.requests()).containsExactly("GET /tariffs/TRF-1");
    }

    @ParameterizedTest(name = "{0} becomes no tariff")
    @ValueSource(strings = {"TRF-404", "TRF-503", "TRF-SLOW"})
    void handlesHttpErrorsAndAnActualReadTimeout(String code) {
        assertThat(client.findTariff(code)).isEmpty();
        assertThat(server.requests()).containsExactly("GET /tariffs/" + code);
    }
}
