package de.campusshop.dispatch.unit.service;

import de.campusshop.dispatch.service.*;

import de.campusshop.dispatch.client.TariffClient;
import de.campusshop.dispatch.dto.CarrierDto;
import de.campusshop.dispatch.dto.DispatchManifest;
import de.campusshop.dispatch.dto.ParcelCharge;
import de.campusshop.dispatch.dto.ParcelDto;
import de.campusshop.dispatch.dto.ShipmentRecord;
import de.campusshop.dispatch.exception.DuplicateManifestException;
import de.campusshop.dispatch.mapper.ManifestMapper;
import de.campusshop.dispatch.model.Rating;
import de.campusshop.dispatch.model.ShipmentItem;
import de.campusshop.dispatch.model.ShipmentState;
import de.campusshop.dispatch.model.Tariff;
import de.campusshop.dispatch.repository.ManifestArchive;
import de.campusshop.dispatch.repository.ShipmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link ShipmentRegistrationService} with <b>mocked</b> repository, archive and
 * tariff client. Cover the success path, the UNRATED path, the duplicate path and the clean-up when
 * the DynamoDB write fails. The mocks are wired for you below.
 */
@ExtendWith(MockitoExtension.class)
class ShipmentRegistrationServiceTest {
    private static final String MANIFEST = "4b1d2c3e-5f60-4a71-8b92-a3b4c5d6e7f8";
    private static final String CARRIER = "9c8b7a65-4d3e-4f21-9a0b-1c2d3e4f5a6b";
    private static final LocalDate DISPATCH_DATE = LocalDate.parse("2026-11-20");

    @Mock
    private ShipmentRepository shipments;
    @Mock
    private ManifestArchive archive;
    @Mock
    private TariffClient tariffClient;

    private ShipmentRegistrationService service;

    private final Clock clock = Clock.fixed(Instant.parse("2026-11-20T09:15:00Z"), ZoneOffset.UTC);

    @BeforeEach
    void setUp() {
        service = new ShipmentRegistrationService(shipments, archive, tariffClient, new ChargeCalculator(),
                new ManifestMapper(), clock);
    }

    @Nested
    @DisplayName("C — Charge calculation and shipment totals")
    class ChargeCalculation {

        @DisplayName("C1/C2, A2 — register, price and index a shipment")
        @Test
        void registersArchivesAndIndexesAShipment() {
            givenKnownTariffs();
            byte[] raw = rawManifest();

            ShipmentRecord result = service.register(manifest(), raw);

            assertThat(UUID.fromString(result.shipmentRef()).toString()).isEqualTo(result.shipmentRef());
            String expectedKey = "manifests/" + CARRIER + "/" + result.shipmentRef() + ".json";
            assertThat(result.manifestNo()).isEqualTo(MANIFEST);
            assertThat(result.carrierId()).isEqualTo(CARRIER);
            assertThat(result.dispatchDate()).isEqualTo(DISPATCH_DATE);
            assertThat(result.registeredAt()).isEqualTo(clock.instant());
            assertThat(result.state()).isEqualTo(ShipmentState.REGISTERED);
            assertThat(result.parcelCount()).isEqualTo(2);
            assertThat(result.totalCharge()).isEqualByComparingTo("16.99");
            assertThat(result.manifestKey()).isEqualTo(expectedKey);
            assertThat(result.parcels()).extracting(ParcelCharge::parcelNo,
                            ParcelCharge::tariffCode, ParcelCharge::rating)
                    .containsExactly(tuple(1, "TRF-1", Rating.RATED), tuple(2, "TRF-2", Rating.RATED));
            assertThat(result.parcels().get(0).charge()).isEqualByComparingTo("8.25");
            assertThat(result.parcels().get(1).charge()).isEqualByComparingTo("8.74");

            ArgumentCaptor<ShipmentItem> saved = ArgumentCaptor.forClass(ShipmentItem.class);
            InOrder order = inOrder(shipments, archive, tariffClient);
            order.verify(shipments).manifestExists(MANIFEST);
            order.verify(archive).archive(eq(expectedKey), aryEq(raw));
            order.verify(tariffClient).findTariff("TRF-1");
            order.verify(tariffClient).findTariff("TRF-2");
            order.verify(shipments).put(saved.capture());
            assertThat(saved.getValue()).isEqualTo(new ShipmentItem(result.shipmentRef(), MANIFEST,
                    CARRIER, DISPATCH_DATE, clock.instant(), ShipmentState.REGISTERED, 2,
                    new BigDecimal("16.99"), expectedKey));
            verify(archive, never()).remove(anyString());
        }

        @DisplayName("C2/C3 — retain and count an unrated parcel")
        @Test
        void unknownTariffLeavesTheParcelUnrated() {
            when(tariffClient.findTariff("TRF-1")).thenReturn(Optional.of(standard()));
            when(tariffClient.findTariff("TRF-2")).thenReturn(Optional.empty());

            ShipmentRecord result = service.register(manifest(), rawManifest());

            assertThat(result.parcelCount()).isEqualTo(2);
            assertThat(result.totalCharge()).isEqualByComparingTo("8.25");
            assertThat(result.parcels()).hasSize(2);
            assertThat(result.parcels().get(0).charge()).isEqualByComparingTo("8.25");
            assertThat(result.parcels().get(1)).isEqualTo(new ParcelCharge(2, "TRF-2", null,
                    new BigDecimal("0.8"), null, null, null, null, Rating.UNRATED));
            ArgumentCaptor<ShipmentItem> saved = ArgumentCaptor.forClass(ShipmentItem.class);
            verify(shipments).put(saved.capture());
            assertThat(saved.getValue().parcelCount()).isEqualTo(2);
            assertThat(saved.getValue().totalCharge()).isEqualByComparingTo("8.25");
            verify(tariffClient).findTariff("TRF-1");
            verify(tariffClient).findTariff("TRF-2");
        }

        // TODO: additional — ST tests appended to the original suite.
        @DisplayName("C2/Q1 — total individually rounded parcel charges")
        @ParameterizedTest(name = "base={0}, perKg={1}, surcharge={2}: {3} + {4} -> {5}")
        @CsvSource({
                "1.23, 0.010, 0.00, 1.26, 1.24, 2.50",
                "1.23, 0.005, 0.00, 1.24, 1.23, 2.47",
                "1.23, 0.000, 0.00, 1.23, 1.23, 2.46",
                "1.23, 0.010, 0.10, 1.38, 1.36, 2.74"
        })
        void totalsIndividuallyRoundedChargesInResponseAndIndex(
                String baseFee, String pricePerKg, String surcharge,
                String firstCharge, String secondCharge, String expectedTotal) {
            // The existing valid manifest has weights 2.5 and 0.8 kg.
            // Row 1: 1.255 -> 1.26 and 1.238 -> 1.24; total 2.50, not 2.49.
            // Row 2: 1.2425 -> 1.24 and 1.234 -> 1.23; total 2.47, not 2.48.
            // Rows 3 and 4 check exact-cent and non-zero-surcharge aggregation.
            for (String tariffCode : List.of("TRF-1", "TRF-2")) {
                when(tariffClient.findTariff(tariffCode)).thenReturn(Optional.of(new Tariff(
                        tariffCode, "Rounding test", new BigDecimal(baseFee),
                        new BigDecimal(pricePerKg), new BigDecimal(surcharge))));
            }

            ShipmentRecord result = service.register(manifest(), rawManifest());

            assertThat(result.parcelCount()).isEqualTo(2);
            assertThat(result.parcels()).hasSize(2);
            assertThat(result.parcels()).extracting(ParcelCharge::parcelNo, ParcelCharge::rating)
                    .containsExactly(tuple(1, Rating.RATED), tuple(2, Rating.RATED));
            assertThat(result.parcels().get(0).charge()).isEqualTo(new BigDecimal(firstCharge));
            assertThat(result.parcels().get(1).charge()).isEqualTo(new BigDecimal(secondCharge));
            assertThat(result.totalCharge()).isEqualTo(new BigDecimal(expectedTotal));

            ArgumentCaptor<ShipmentItem> saved = ArgumentCaptor.forClass(ShipmentItem.class);
            verify(shipments).put(saved.capture());
            assertThat(saved.getValue().totalCharge()).isEqualTo(new BigDecimal(expectedTotal));
            assertThat(saved.getValue().parcelCount()).isEqualTo(2);
            assertThat(saved.getValue().shipmentRef()).isEqualTo(result.shipmentRef());
        }

        @Test
        @DisplayName("C2/C3 — retain all parcels when every tariff is unknown")
        void registersAnEntirelyUnratedShipmentWithZeroTotal() {
            when(tariffClient.findTariff(anyString())).thenReturn(Optional.empty());

            ShipmentRecord result = service.register(manifest(), rawManifest());

            assertThat(result.parcelCount()).isEqualTo(2);
            assertThat(result.totalCharge()).isEqualByComparingTo("0");
            assertThat(result.parcels()).containsExactly(
                    new ParcelCharge(1, "TRF-1", null, new BigDecimal("2.5"),
                            null, null, null, null, Rating.UNRATED),
                    new ParcelCharge(2, "TRF-2", null, new BigDecimal("0.8"),
                            null, null, null, null, Rating.UNRATED));
            ArgumentCaptor<ShipmentItem> saved = ArgumentCaptor.forClass(ShipmentItem.class);
            verify(shipments).put(saved.capture());
            assertThat(saved.getValue().parcelCount()).isEqualTo(2);
            assertThat(saved.getValue().totalCharge()).isEqualByComparingTo("0");
            verify(archive).archive(eq(result.manifestKey()), aryEq(rawManifest()));
            verify(archive, never()).remove(anyString());
        }
    }

    @Nested
    @DisplayName("A — Manifest archiving and failure clean-up")
    class ManifestArchiving {

        @DisplayName("A4 — clean up the archive after a failed index write")
        @Test
        void failedIndexWriteRemovesTheArchivedManifest() {
            givenKnownTariffs();
            RuntimeException failure = new RuntimeException("index unavailable");
            doThrow(failure).when(shipments).put(any(ShipmentItem.class));

            assertThatThrownBy(() -> service.register(manifest(), rawManifest())).isSameAs(failure);

            ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
            ArgumentCaptor<ShipmentItem> saved = ArgumentCaptor.forClass(ShipmentItem.class);
            InOrder order = inOrder(archive, shipments);
            order.verify(shipments).manifestExists(MANIFEST);
            order.verify(archive).archive(key.capture(), aryEq(rawManifest()));
            order.verify(shipments).put(saved.capture());
            order.verify(archive).remove(key.getValue());
            assertThat(key.getValue()).isEqualTo(
                    "manifests/" + CARRIER + "/" + saved.getValue().shipmentRef() + ".json");
        }

        // TODO: additional — ST failure-path tests appended to the original suite.
        @Test
        @DisplayName("A4 — preserve the index error when archive clean-up also fails")
        void preservesBothFailuresWhenCleanUpFails() {
            givenKnownTariffs();
            RuntimeException indexFailure = new RuntimeException("index unavailable");
            RuntimeException cleanUpFailure = new RuntimeException("archive clean-up failed");
            doThrow(indexFailure).when(shipments).put(any(ShipmentItem.class));
            doThrow(cleanUpFailure).when(archive).remove(anyString());

            assertThatThrownBy(() -> service.register(manifest(), rawManifest()))
                    .isSameAs(indexFailure)
                    .satisfies(error -> assertThat(error.getSuppressed()).containsExactly(cleanUpFailure));
            ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
            var order = inOrder(archive, shipments);
            order.verify(shipments).manifestExists(MANIFEST);
            order.verify(archive).archive(key.capture(), aryEq(rawManifest()));
            order.verify(shipments).put(any(ShipmentItem.class));
            order.verify(archive).remove(key.getValue());
        }

        @Test
        @DisplayName("A2 — archive failure prevents pricing and index writes")
        void archiveFailureStopsRegistrationBeforePricing() {
            RuntimeException failure = new RuntimeException("archive unavailable");
            doThrow(failure).when(archive).archive(anyString(), any(byte[].class));

            assertThatThrownBy(() -> service.register(manifest(), rawManifest())).isSameAs(failure);
            verify(shipments).manifestExists(MANIFEST);
            verifyNoMoreInteractions(shipments);
            verifyNoInteractions(tariffClient);
            verify(archive).archive(anyString(), aryEq(rawManifest()));
            verifyNoMoreInteractions(archive);
        }
    }

    @Nested
    @DisplayName("O — Other project requirements")
    class OtherRequirements {

        @DisplayName("O2 — reject a duplicate before writing")
        @Test
        void duplicateManifestIsRejectedBeforeAnythingIsWritten() {
            when(shipments.manifestExists(MANIFEST)).thenReturn(true);

            assertThatThrownBy(() -> service.register(manifest(), rawManifest()))
                    .isInstanceOf(DuplicateManifestException.class).hasMessageContaining(MANIFEST);

            verify(shipments).manifestExists(MANIFEST);
            verifyNoMoreInteractions(shipments);
            verifyNoInteractions(archive, tariffClient);
        }
    }

    private void givenKnownTariffs() {
        when(tariffClient.findTariff("TRF-1")).thenReturn(Optional.of(standard()));
        when(tariffClient.findTariff("TRF-2")).thenReturn(Optional.of(new Tariff("TRF-2", "Express",
                new BigDecimal("6.00"), new BigDecimal("2.00"), new BigDecimal("0.15"))));
    }

    private Tariff standard() {
        return new Tariff("TRF-1", "Standard", new BigDecimal("4.50"),
                new BigDecimal("1.20"), new BigDecimal("0.10"));
    }

    private DispatchManifest manifest() {
        return new DispatchManifest(MANIFEST,
                new CarrierDto(CARRIER, "Campus Couriers", "ops@campus-couriers.example"),
                DISPATCH_DATE, "EDI-01",
                List.of(new ParcelDto("TRF-1", new BigDecimal("2.5")),
                        new ParcelDto("TRF-2", new BigDecimal("0.8"))));
    }

    private byte[] rawManifest() {
        return """
                {
                  "manifestNo": "%s",
                  "carrier": {
                    "carrierId": "%s",
                    "name": "Campus Couriers",
                    "contactEmail": "ops@campus-couriers.example"
                  },
                  "dispatchDate": "2026-11-20",
                  "originWarehouse": "EDI-01",
                  "parcels": [
                    { "tariffCode": "TRF-1", "weightKg": 2.5 },
                    { "tariffCode": "TRF-2", "weightKg": 0.8 }
                  ],
                  "carrierInternalNotes": "preserve  these spaces"
                }
                """.formatted(MANIFEST, CARRIER).getBytes(StandardCharsets.UTF_8);
    }
}
