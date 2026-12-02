package de.campusshop.dispatch.unit.client;

import de.campusshop.dispatch.client.*;

import de.campusshop.dispatch.dto.TariffResponse;
import de.campusshop.dispatch.mapper.ManifestMapper;
import de.campusshop.dispatch.model.Tariff;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.SocketTimeoutException;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("C1/C3 — Tariff client with a mocked HTTP transport")
class RestTariffClientTest {
    @Mock private ManifestMapper mapper;
    private MockRestServiceServer server;
    private RestTariffClient client;

    @BeforeEach
    void setUp() {
        var builder = RestClient.builder().baseUrl("http://tariff.test");
        server = MockRestServiceServer.bindTo(builder).build();
        client = new RestTariffClient(builder.build(), mapper);
    }

    @AfterEach
    void verifyRequests() {
        server.verify();
    }

    @Test
    void requestsTheTariffAndMapsAValidResponse() {
        var expected = new Tariff("TRF-1", "Standard", new BigDecimal("4.50"),
                new BigDecimal("1.20"), new BigDecimal("0.10"));
        when(mapper.toTariff(any(TariffResponse.class))).thenReturn(expected);
        server.expect(requestTo("http://tariff.test/tariffs/TRF-1"))
                .andExpect(method(HttpMethod.GET)).andRespond(withSuccess("""
                {"tariffCode":"TRF-1","serviceName":"Standard","baseFee":4.50,
                 "pricePerKg":1.20,"fuelSurchargeRate":0.10,"transitDays":2,"extra":"ignored"}
                """, MediaType.APPLICATION_JSON));
        assertThat(client.findTariff("TRF-1")).contains(expected);
        var response = ArgumentCaptor.forClass(TariffResponse.class);
        verify(mapper).toTariff(response.capture());
        assertThat(response.getValue()).isEqualTo(new TariffResponse(
                "TRF-1", "Standard", new BigDecimal("4.50"), new BigDecimal("1.20"),
                new BigDecimal("0.10"), 2));
    }

    @ParameterizedTest
    @ValueSource(ints = {404, 500, 503})
    void reportsNoTariffForHttpFailure(int status) {
        server.expect(requestTo("http://tariff.test/tariffs/TRF-1"))
                .andRespond(withStatus(HttpStatus.valueOf(status)));
        assertThat(client.findTariff("TRF-1")).isEmpty();
        verifyNoInteractions(mapper);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void reportsNoTariffForTransportFailure(boolean timeout) {
        IOException failure = timeout ? new SocketTimeoutException("simulated timeout")
                : new IOException("simulated connection failure");
        server.expect(requestTo("http://tariff.test/tariffs/TRF-1")).andRespond(withException(failure));
        assertThat(client.findTariff("TRF-1")).isEmpty();
        verifyNoInteractions(mapper);
    }

    @Test
    void reportsNoTariffForAnEmptyBody() {
        server.expect(requestTo("http://tariff.test/tariffs/TRF-1"))
                .andRespond(withSuccess("", MediaType.APPLICATION_JSON));
        assertThat(client.findTariff("TRF-1")).isEmpty();
        verifyNoInteractions(mapper);
    }

    @Test
    void reportsNoTariffForUnreadableJson() {
        server.expect(requestTo("http://tariff.test/tariffs/TRF-1"))
                .andRespond(withSuccess("{broken", MediaType.APPLICATION_JSON));
        assertThat(client.findTariff("TRF-1")).isEmpty();
        verifyNoInteractions(mapper);
    }
}
