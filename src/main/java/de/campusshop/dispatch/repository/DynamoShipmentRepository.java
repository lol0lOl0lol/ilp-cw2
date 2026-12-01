package de.campusshop.dispatch.repository;

import de.campusshop.dispatch.config.DispatchProperties;
import de.campusshop.dispatch.model.ShipmentItem;
import de.campusshop.dispatch.model.ShipmentState;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.DeleteItemRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemResponse;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;
import software.amazon.awssdk.services.dynamodb.model.QueryRequest;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * DynamoDB implementation of {@link ShipmentRepository}. The table and both GSIs are pre-created by
 * the environment; never create them here. Use {@code GetItem} and {@code Query} only — no
 * {@code Scan}.
 *
 * <ul>
 *   <li>partition key {@code shipmentRef};</li>
 *   <li>{@code manifest-index}: partition key {@code manifestNo} (duplicate check);</li>
 *   <li>{@code carrier-dispatch-index}: partition key {@code carrierId}, sort key {@code dispatchDate}.</li>
 * </ul>
 *
 * <p>TODO (student): implement the five methods — see CW2 spec §4.2 and Appendix D.
 */
@Repository
@Profile("!inmemory")
public class DynamoShipmentRepository implements ShipmentRepository {

    static final String MANIFEST_INDEX = "manifest-index";
    static final String CARRIER_DISPATCH_INDEX = "carrier-dispatch-index";

    private final DynamoDbClient dynamo;
    private final String table;

    public DynamoShipmentRepository(DynamoDbClient dynamo, DispatchProperties properties) {
        this.dynamo = dynamo;
        this.table = properties.shipments().table();
    }

    @Override
    public void put(ShipmentItem item) {
        // TODO: test (PutItem; write totalCharge with toPlainString())
        Map<String, AttributeValue> attributes = new HashMap<>();
        attributes.put("shipmentRef", AttributeValue.builder().s(item.shipmentRef()).build());
        attributes.put("manifestNo", AttributeValue.builder().s(item.manifestNo()).build());
        attributes.put("carrierId", AttributeValue.builder().s(item.carrierId()).build());
        attributes.put("dispatchDate", AttributeValue.builder().s(item.dispatchDate().toString()).build());
        attributes.put("registeredAt", AttributeValue.builder().s(item.registeredAt().toString()).build());
        attributes.put("state", AttributeValue.builder().s(item.state().name()).build());
        attributes.put("parcelCount", AttributeValue.builder().n(Integer.toString(item.parcelCount())).build());
        attributes.put("totalCharge", AttributeValue.builder().n(item.totalCharge().toPlainString()).build());
        attributes.put("manifestKey", AttributeValue.builder().s(item.manifestKey()).build());

        PutItemRequest request = PutItemRequest.builder()
                .tableName(table)
                .item(attributes)
                .build();
        dynamo.putItem(request);
    }

    @Override
    public Optional<ShipmentItem> get(String shipmentRef) {
        // TODO: test (GetItem)
        GetItemRequest request = GetItemRequest.builder()
                .tableName(table)
                .key(Map.of("shipmentRef", AttributeValue.builder().s(shipmentRef).build()))
                .consistentRead(true)
                .build();
        GetItemResponse response = dynamo.getItem(request);
        if (!response.hasItem()) {
            return Optional.empty();
        }

        Map<String, AttributeValue> attributes = response.item();
        return Optional.of(new ShipmentItem(
                attributes.get("shipmentRef").s(),
                attributes.get("manifestNo").s(),
                attributes.get("carrierId").s(),
                LocalDate.parse(attributes.get("dispatchDate").s()),
                Instant.parse(attributes.get("registeredAt").s()),
                ShipmentState.valueOf(attributes.get("state").s()),
                Integer.parseInt(attributes.get("parcelCount").n()),
                new BigDecimal(attributes.get("totalCharge").n()),
                attributes.get("manifestKey").s()
        ));
    }

    @Override
    public boolean manifestExists(String manifestNo) {
        // TODO: test (Query on manifest-index)
        QueryRequest request = QueryRequest.builder()
                .tableName(table)
                .indexName(MANIFEST_INDEX)
                .keyConditionExpression("manifestNo = :m")
                .expressionAttributeValues(Map.of(":m", AttributeValue.builder().s(manifestNo).build()))
                .limit(1)
                .build();
        return !dynamo.query(request).items().isEmpty();
    }

    @Override
    public List<ShipmentItem> listByCarrier(String carrierId) {
        // TODO: test (Query on carrier-dispatch-index, oldest dispatchDate first)
        QueryRequest request = QueryRequest.builder()
                .tableName(table)
                .indexName(CARRIER_DISPATCH_INDEX)
                .keyConditionExpression("carrierId = :c")
                .expressionAttributeValues(Map.of(":c", AttributeValue.builder().s(carrierId).build()))
                .scanIndexForward(true)
                .build();

        List<ShipmentItem> shipments = new ArrayList<>();
        for (Map<String, AttributeValue> attributes : dynamo.queryPaginator(request).items()) {
            shipments.add(new ShipmentItem(
                    attributes.get("shipmentRef").s(),
                    attributes.get("manifestNo").s(),
                    attributes.get("carrierId").s(),
                    LocalDate.parse(attributes.get("dispatchDate").s()),
                    Instant.parse(attributes.get("registeredAt").s()),
                    ShipmentState.valueOf(attributes.get("state").s()),
                    Integer.parseInt(attributes.get("parcelCount").n()),
                    new BigDecimal(attributes.get("totalCharge").n()),
                    attributes.get("manifestKey").s()
            ));
        }
        return shipments;
    }

    @Override
    public void remove(String shipmentRef) {
        // TODO: test (DeleteItem)
        DeleteItemRequest request = DeleteItemRequest.builder()
                .tableName(table)
                .key(Map.of("shipmentRef", AttributeValue.builder().s(shipmentRef).build()))
                .build();
        dynamo.deleteItem(request);
    }
}
