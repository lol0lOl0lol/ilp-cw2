package de.campusshop.dispatch.service;

import de.campusshop.dispatch.dto.ShipmentSummary;
import de.campusshop.dispatch.exception.ShipmentNotFoundException;
import de.campusshop.dispatch.mapper.ManifestMapper;
import de.campusshop.dispatch.model.ShipmentItem;
import de.campusshop.dispatch.repository.ManifestArchive;
import de.campusshop.dispatch.repository.ShipmentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * Read and delete operations on registered shipments. Unknown shipments end in
 * {@code ShipmentNotFoundException} (404).
 * <p>
 * Deletion policy: delete both the archived manifest and the shipment index.
 */
@Service
public class ShipmentQueryService {

    private static final Logger log = LoggerFactory.getLogger(ShipmentQueryService.class);

    private final ShipmentRepository shipments;
    private final ManifestArchive archive;
    private final ManifestMapper mapper;

    public ShipmentQueryService(ShipmentRepository shipments, ManifestArchive archive, ManifestMapper mapper) {
        this.shipments = shipments;
        this.archive = archive;
        this.mapper = mapper;
    }

    public ShipmentSummary find(String shipmentRef) {
        // TODO: test
        return mapper.toSummary(
                shipments.get(shipmentRef).orElseThrow(() -> new ShipmentNotFoundException(shipmentRef))
        );
    }

    /** Oldest dispatchDate first. */
    public List<ShipmentSummary> listByCarrier(String carrierId) {
        // TODO: test
        return shipments.listByCarrier(carrierId).stream().map(mapper::toSummary).toList();
    }

    /** The archived manifest bytes. */
    public byte[] manifest(String shipmentRef) {
        // TODO: test
        ShipmentItem shipmentItem = shipments.get(shipmentRef)
                .orElseThrow(() -> new ShipmentNotFoundException(shipmentRef));

        return archive.fetch(shipmentItem.manifestKey()).orElseThrow(() -> new ShipmentNotFoundException(shipmentRef));
    }

    public void delete(String shipmentRef) {
        // TODO: test
        ShipmentItem shipmentItem = shipments.get(shipmentRef)
                .orElseThrow(() -> new ShipmentNotFoundException(shipmentRef));

        archive.remove(shipmentItem.manifestKey());
        shipments.remove(shipmentRef);
    }
}
