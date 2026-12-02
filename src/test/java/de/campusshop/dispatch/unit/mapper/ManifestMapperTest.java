package de.campusshop.dispatch.unit.mapper;

import de.campusshop.dispatch.mapper.*;

import de.campusshop.dispatch.dto.*;
import de.campusshop.dispatch.model.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("C1–C3/Q1 — Tariff and shipment mapping")
class ManifestMapperTest {
    private final ManifestMapper mapper = new ManifestMapper();
    private final Tariff tariff = new Tariff("TRF-1", "Standard",
            new BigDecimal("4.5012"), new BigDecimal("1.2034"), new BigDecimal("0.1056"));

    @Test
    void mapsExternalTariffWithoutRoundingItsDecimalFields() {
        var response = new TariffResponse("TRF-1", "Standard",
                new BigDecimal("4.5012"), new BigDecimal("1.2034"), new BigDecimal("0.1056"), 3);
        assertThat(mapper.toTariff(response)).isEqualTo(tariff);
    }

    @Test
    void preservesRatedFieldsAndTheSuppliedCharge() {
        var parcel = new RatedParcel(1, "TRF-1", new BigDecimal("2.50"), tariff, new BigDecimal("8.25"));
        assertThat(mapper.toParcelCharge(parcel)).isEqualTo(new ParcelCharge(
                1, "TRF-1", "Standard", new BigDecimal("2.50"),
                new BigDecimal("4.5012"), new BigDecimal("1.2034"),
                new BigDecimal("0.1056"), new BigDecimal("8.25"), Rating.RATED));
    }

    @Test
    void leavesAllTariffAndChargeFieldsNullForAnUnratedParcel() {
        var parcel = new RatedParcel(2, "UNKNOWN", new BigDecimal("0.80"), null, null);
        assertThat(mapper.toParcelCharge(parcel)).isEqualTo(new ParcelCharge(
                2, "UNKNOWN", null, new BigDecimal("0.80"), null, null, null, null, Rating.UNRATED));
    }

    @Test
    void mapsRegistrationMetadataAndPreservesParcelOrder() {
        var rated = new RatedParcel(1, "TRF-1", new BigDecimal("2.50"), tariff, new BigDecimal("8.25"));
        var unrated = new RatedParcel(2, "UNKNOWN", new BigDecimal("0.80"), null, null);
        ShipmentRecord result = mapper.toRecord(item(), List.of(rated, unrated));
        assertThat(result).isEqualTo(new ShipmentRecord("ref", "manifest", "carrier",
                LocalDate.parse("2026-11-20"), Instant.EPOCH, ShipmentState.REGISTERED,
                2, new BigDecimal("8.25"), "archive-key", List.of(
                new ParcelCharge(1, "TRF-1", "Standard", new BigDecimal("2.50"),
                        new BigDecimal("4.5012"), new BigDecimal("1.2034"), new BigDecimal("0.1056"),
                        new BigDecimal("8.25"), Rating.RATED),
                new ParcelCharge(2, "UNKNOWN", null, new BigDecimal("0.80"),
                        null, null, null, null, Rating.UNRATED))));
    }

    @Test
    void mapsSummaryMetadataTotalsAndArchiveKey() {
        assertThat(mapper.toSummary(item())).isEqualTo(new ShipmentSummary(
                "ref", "manifest", "carrier", LocalDate.parse("2026-11-20"), Instant.EPOCH,
                ShipmentState.REGISTERED, 2, new BigDecimal("8.25"), "archive-key"));
    }

    private ShipmentItem item() {
        return new ShipmentItem("ref", "manifest", "carrier", LocalDate.parse("2026-11-20"),
                Instant.EPOCH, ShipmentState.REGISTERED, 2, new BigDecimal("8.25"), "archive-key");
    }
}
