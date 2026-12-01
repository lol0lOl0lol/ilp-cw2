package de.campusshop.dispatch.service;

import de.campusshop.dispatch.client.TariffClient;
import de.campusshop.dispatch.dto.DispatchManifest;
import de.campusshop.dispatch.dto.ParcelDto;
import de.campusshop.dispatch.dto.ShipmentRecord;
import de.campusshop.dispatch.exception.DuplicateManifestException;
import de.campusshop.dispatch.mapper.ManifestMapper;
import de.campusshop.dispatch.model.RatedParcel;
import de.campusshop.dispatch.model.ShipmentItem;
import de.campusshop.dispatch.model.ShipmentState;
import de.campusshop.dispatch.model.Tariff;
import de.campusshop.dispatch.repository.ManifestArchive;
import de.campusshop.dispatch.repository.ShipmentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;

/**
 * Registers a validated manifest. Dependencies are wired for you through constructor injection.
 *
 * <p>TODO (student): implement {@link #register} in the order of CW2 spec §4.0 — duplicate check,
 * archive in S3, price every parcel, index in DynamoDB, and remove the archived object again if the
 * DynamoDB write fails.
 */
@Service
public class ShipmentRegistrationService {

    private static final Logger log = LoggerFactory.getLogger(ShipmentRegistrationService.class);

    private final ShipmentRepository shipments;
    private final ManifestArchive archive;
    private final TariffClient tariffClient;
    private final ChargeCalculator calculator;
    private final ManifestMapper mapper;
    private final Clock clock;

    public ShipmentRegistrationService(ShipmentRepository shipments, ManifestArchive archive, TariffClient tariffClient,
                                       ChargeCalculator calculator, ManifestMapper mapper, Clock clock) {
        this.shipments = shipments;
        this.archive = archive;
        this.tariffClient = tariffClient;
        this.calculator = calculator;
        this.mapper = mapper;
        this.clock = clock;
    }

    /**
     * @param manifest    the parsed and validated manifest
     * @param rawManifest the request body exactly as received; this is what goes to S3
     */
    public ShipmentRecord register(DispatchManifest manifest, byte[] rawManifest) {
        // TODO: test
        if (shipments.manifestExists(manifest.manifestNo())) {
            throw new DuplicateManifestException(manifest.manifestNo());
        }

        String shipmentRef = UUID.randomUUID().toString();
        Instant registeredAt = clock.instant();
        String manifestKey = String.format("%s/%s/%s.json",
                "manifests",
                manifest.carrier().carrierId(),
                shipmentRef
        );

        archive.archive(manifestKey, rawManifest);

        // get ratedParcels, parcelCount and totalCharge
        ArrayList<RatedParcel> ratedParcels = new ArrayList<>();
        int parcelCount = 0;
        BigDecimal totalCharge = BigDecimal.ZERO;
        for (ParcelDto parcel : manifest.parcels()) {
            String tariffCode = parcel.tariffCode();
            BigDecimal weightKg = parcel.weightKg();

            Optional<Tariff> tariff = tariffClient.findTariff(tariffCode);
            BigDecimal charge = tariff.map(value -> calculator.charge(value, weightKg)).orElse(null);
            totalCharge = totalCharge.add(charge == null ? BigDecimal.ZERO : charge);

            ratedParcels.add(new RatedParcel(
                    ++parcelCount,
                    tariffCode,
                    weightKg,
                    tariff.orElse(null),
                    charge
            ));
        }

        ShipmentItem shipmentItem = new ShipmentItem(
                shipmentRef,
                manifest.manifestNo(),
                manifest.carrier().carrierId(),
                manifest.dispatchDate(),
                registeredAt,
                ShipmentState.REGISTERED,
                parcelCount,
                totalCharge,
                manifestKey
        );

        try { shipments.put(shipmentItem); } catch (RuntimeException e1) {
            try {
                archive.remove(manifestKey);
            } catch (Exception e2) {
                e1.addSuppressed(e2);
            }
            throw e1;
        }

        return mapper.toRecord(shipmentItem, ratedParcels);
    }
}
