package de.campusshop.dispatch.unit.service;

import de.campusshop.dispatch.service.*;

import de.campusshop.dispatch.exception.ShipmentNotFoundException;
import de.campusshop.dispatch.mapper.ManifestMapper;
import de.campusshop.dispatch.model.ShipmentItem;
import de.campusshop.dispatch.model.ShipmentState;
import de.campusshop.dispatch.dto.ShipmentSummary;
import de.campusshop.dispatch.repository.ManifestArchive;
import de.campusshop.dispatch.repository.ShipmentRepository;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ShipmentQueryServiceTest {
    private static final String REF = "00000000-0000-4000-8000-000000000001";
    private static final String KEY = "manifests/carrier/" + REF + ".json";
    @Mock private ShipmentRepository shipments;
    @Mock private ManifestArchive archive;
    private ShipmentQueryService service;

    @BeforeEach
    void setUp() {
        service = new ShipmentQueryService(shipments, archive, new ManifestMapper());
    }

    @Nested @DisplayName("A3 — Original manifest retrieval")
    class Archiving {
        @Test
        void returnsOriginalBytesFromTheIndexedKey() {
            byte[] raw = "{ \"extra\": \"运单\" }\n".getBytes(StandardCharsets.UTF_8);
            when(shipments.get(REF)).thenReturn(Optional.of(item()));
            when(archive.fetch(KEY)).thenReturn(Optional.of(raw));
            assertThat(service.manifest(REF)).containsExactly(raw);
            verify(archive).fetch(KEY);
            verifyNoMoreInteractions(archive);
        }

        @Test
        void missingShipmentDoesNotFetchAnArchive() {
            when(shipments.get(REF)).thenReturn(Optional.empty());
            assertThatThrownBy(() -> service.manifest(REF))
                    .isInstanceOf(ShipmentNotFoundException.class).hasMessageContaining(REF);
            verifyNoInteractions(archive);
        }

        @Test
        void missingArchiveIsReported() {
            when(shipments.get(REF)).thenReturn(Optional.of(item()));
            when(archive.fetch(KEY)).thenReturn(Optional.empty());
            assertThatThrownBy(() -> service.manifest(REF)).isInstanceOf(ShipmentNotFoundException.class);
        }

        @Test
        void archiveReadFailurePropagates() {
            RuntimeException failure = new RuntimeException("archive unavailable");
            when(shipments.get(REF)).thenReturn(Optional.of(item()));
            when(archive.fetch(KEY)).thenThrow(failure);
            assertThatThrownBy(() -> service.manifest(REF)).isSameAs(failure);
        }
    }

    @Nested @DisplayName("C2 support — Shipment summaries")
    class SummaryQueries {
        @Test
        void mapsAnExistingSummary() {
            when(shipments.get(REF)).thenReturn(Optional.of(item()));
            assertThat(service.find(REF)).isEqualTo(summary());
            verifyNoInteractions(archive);
        }

        @Test
        void reportsAnUnknownSummary() {
            when(shipments.get(REF)).thenReturn(Optional.empty());
            assertThatThrownBy(() -> service.find(REF)).isInstanceOf(ShipmentNotFoundException.class);
        }

    }

    private ShipmentItem item() {
        return new ShipmentItem(REF, "manifest", "carrier", LocalDate.parse("2026-11-20"),
                Instant.EPOCH, ShipmentState.REGISTERED, 2, new BigDecimal("8.25"), KEY);
    }

    private ShipmentSummary summary() {
        return new ShipmentSummary(REF, "manifest", "carrier", LocalDate.parse("2026-11-20"),
                Instant.EPOCH, ShipmentState.REGISTERED, 2, new BigDecimal("8.25"), KEY);
    }
}
