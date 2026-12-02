package de.campusshop.dispatch.repository;

import de.campusshop.dispatch.config.DispatchProperties;
import de.campusshop.dispatch.model.ShipmentItem;
import de.campusshop.dispatch.model.ShipmentState;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DynamoShipmentRepositoryTest {
    private static final String TABLE = "test-shipment-table";
    @Mock private DynamoDbClient dynamo;
    private DynamoShipmentRepository repository;

    @BeforeEach
    void setUp() {
        repository = new DynamoShipmentRepository(dynamo,
                new DispatchProperties(null, new DispatchProperties.Shipments(TABLE), null));
    }

    @Nested @DisplayName("C/A — Shipment index data")
    class IndexData {
        @Test
        void writesTheCompleteShipmentItem() {
            repository.put(item("8.25"));
            var request = ArgumentCaptor.forClass(PutItemRequest.class);
            verify(dynamo).putItem(request.capture());
            assertThat(request.getValue().tableName()).isEqualTo(TABLE);
            assertThat(request.getValue().item()).isEqualTo(attributes("8.25"));
            verifyNoMoreInteractions(dynamo);
        }

        @Test
        void writesNumbersWithoutExponentNotation() {
            repository.put(item("1E+3"));
            var request = ArgumentCaptor.forClass(PutItemRequest.class);
            verify(dynamo).putItem(request.capture());
            assertThat(request.getValue().item().get("totalCharge").n()).isEqualTo("1000");
        }

        @Test
        void readsTheCompleteItemAndDecimalPrecision() {
            when(dynamo.getItem(any(GetItemRequest.class))).thenReturn(
                    GetItemResponse.builder().item(attributes("8.2500")).build());
            assertThat(repository.get("ref")).contains(item("8.2500"));
            var request = ArgumentCaptor.forClass(GetItemRequest.class);
            verify(dynamo).getItem(request.capture());
            assertThat(request.getValue().tableName()).isEqualTo(TABLE);
            assertThat(request.getValue().key()).isEqualTo(Map.of("shipmentRef", text("ref")));
            assertThat(request.getValue().consistentRead()).isTrue();
        }

        @Test
        void missingItemReturnsAnEmptyResult() {
            when(dynamo.getItem(any(GetItemRequest.class))).thenReturn(GetItemResponse.builder().build());
            assertThat(repository.get("ref")).isEmpty();
        }
    }

    @Nested @DisplayName("D — Shipment index removal")
    class Deletion {
        @Test
        void deletesOnlyTheRequestedReference() {
            repository.remove("ref");
            var request = ArgumentCaptor.forClass(DeleteItemRequest.class);
            verify(dynamo).deleteItem(request.capture());
            assertThat(request.getValue().tableName()).isEqualTo(TABLE);
            assertThat(request.getValue().key()).isEqualTo(Map.of("shipmentRef", text("ref")));
            verifyNoMoreInteractions(dynamo);
        }
    }

    @Nested @DisplayName("A/D — SDK failures")
    class Failures {
        @ParameterizedTest @ValueSource(strings = {"write", "read", "delete"})
        void unexpectedFailuresPropagate(String operation) {
            var failure = DynamoDbException.builder().message("unavailable").statusCode(503).build();
            switch (operation) {
                case "write" -> {
                    when(dynamo.putItem(any(PutItemRequest.class))).thenThrow(failure);
                    assertThatThrownBy(() -> repository.put(item("8.25"))).isSameAs(failure);
                }
                case "read" -> {
                    when(dynamo.getItem(any(GetItemRequest.class))).thenThrow(failure);
                    assertThatThrownBy(() -> repository.get("ref")).isSameAs(failure);
                }
                case "delete" -> {
                    when(dynamo.deleteItem(any(DeleteItemRequest.class))).thenThrow(failure);
                    assertThatThrownBy(() -> repository.remove("ref")).isSameAs(failure);
                }
                default -> throw new AssertionError(operation);
            }
        }
    }

    private ShipmentItem item(String total) {
        return new ShipmentItem("ref", "manifest", "carrier", LocalDate.parse("2026-11-20"),
                Instant.EPOCH, ShipmentState.REGISTERED, 2, new BigDecimal(total), "archive-key");
    }

    private Map<String, AttributeValue> attributes(String total) {
        return Map.of("shipmentRef", text("ref"), "manifestNo", text("manifest"),
                "carrierId", text("carrier"), "dispatchDate", text("2026-11-20"),
                "registeredAt", text("1970-01-01T00:00:00Z"), "state", text("REGISTERED"),
                "parcelCount", number("2"), "totalCharge", number(total), "manifestKey", text("archive-key"));
    }

    private AttributeValue text(String value) {
        return AttributeValue.builder().s(value).build();
    }

    private AttributeValue number(String value) {
        return AttributeValue.builder().n(value).build();
    }
}
