package de.campusshop.dispatch.system;

import com.fasterxml.jackson.databind.JsonNode;
import de.campusshop.dispatch.model.ShipmentItem;
import de.campusshop.dispatch.repository.*;
import de.campusshop.dispatch.integration.support.ControlledTariffServer;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.*;
import org.springframework.http.*;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(ManifestWorkflowSystemTest.FailureControls.class)
@EnabledIfEnvironmentVariable(named = "ST_INTEGRATION_AWS_ENDPOINT", matches = ".+")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DisplayName("C/A — Real HTTP and LocalStack workflow")
class ManifestWorkflowSystemTest {
    private static final String SUFFIX = UUID.randomUUID().toString().replace("-", "");
    private static final String BUCKET = "st-cad-" + SUFFIX;
    private static final String TABLE = "st-cad-" + SUFFIX;
    private static ControlledTariffServer tariffs;
    @Autowired private TestRestTemplate http;
    @Autowired private S3Client s3;
    @Autowired private DynamoDbClient dynamo;
    @Autowired private ControlledArchive archive;
    @Autowired private ControlledRepository repository;

    private static synchronized ControlledTariffServer tariffServer() {
        if (tariffs == null) tariffs = new ControlledTariffServer();
        return tariffs;
    }

    @DynamicPropertySource
    static void configuration(DynamicPropertyRegistry properties) {
        ControlledTariffServer server = tariffServer();
        properties.add("dispatch.aws.endpoint", () -> System.getenv("ST_INTEGRATION_AWS_ENDPOINT"));
        properties.add("dispatch.aws.region", () -> "eu-central-1");
        properties.add("dispatch.aws.access-key", () -> "test");
        properties.add("dispatch.aws.secret-key", () -> "test");
        properties.add("dispatch.archive.bucket", () -> BUCKET);
        properties.add("dispatch.shipments.table", () -> TABLE);
        properties.add("tariff-service.mode", () -> "rest");
        properties.add("tariff-service.url", server::baseUrl);
        properties.add("tariff-service.timeout-ms", () -> 250);
    }

    @BeforeAll
    void provisionTestResources() {
        s3.createBucket(CreateBucketRequest.builder().bucket(BUCKET).createBucketConfiguration(
                CreateBucketConfiguration.builder().locationConstraint(BucketLocationConstraint.EU_CENTRAL_1).build()).build());
        dynamo.createTable(CreateTableRequest.builder().tableName(TABLE).billingMode(BillingMode.PAY_PER_REQUEST)
                .attributeDefinitions(attribute("shipmentRef"), attribute("manifestNo"),
                        attribute("carrierId"), attribute("dispatchDate"))
                .keySchema(key("shipmentRef", KeyType.HASH))
                .globalSecondaryIndexes(index("manifest-index", key("manifestNo", KeyType.HASH)),
                        index("carrier-dispatch-index", key("carrierId", KeyType.HASH), key("dispatchDate", KeyType.RANGE)))
                .build());
        try (var waiter = dynamo.waiter()) {
            waiter.waitUntilTableExists(DescribeTableRequest.builder().tableName(TABLE).build());
        }
    }

    @BeforeEach
    void resetControls() {
        archive.failWrite = false;
        archive.failDelete = false;
        archive.lastKey = null;
        repository.failWrite = false;
        repository.failDelete = false;
        tariffs.clearRequests();
    }

    @AfterEach
    void cleanFixtures() {
        // Test-only provisioning/inspection may scan; application lookups still use GetItem/Query.
        for (var item : dynamo.scanPaginator(ScanRequest.builder().tableName(TABLE).consistentRead(true).build()).items()) {
            dynamo.deleteItem(DeleteItemRequest.builder().tableName(TABLE)
                    .key(Map.of("shipmentRef", item.get("shipmentRef"))).build());
        }
        for (String object : objectKeys()) {
            s3.deleteObject(DeleteObjectRequest.builder().bucket(BUCKET).key(object).build());
        }
    }

    @AfterAll
    void removeTestResources() {
        try {
            dynamo.deleteTable(DeleteTableRequest.builder().tableName(TABLE).build());
            s3.deleteBucket(DeleteBucketRequest.builder().bucket(BUCKET).build());
        } finally {
            tariffs.close();
        }
    }

    @Nested @DisplayName("C — HTTP tariff results and persisted charges")
    class Calculation {
        @Test
        void persistsTheSumOfIndividuallyRoundedCharges() {
            byte[] raw = manifest("pretty", "TRF-ROUND", "TRF-ROUND", "0.5", "0.5");
            JsonNode result = register(raw);
            assertThat(result.path("parcels").get(0).path("charge").decimalValue()).isEqualByComparingTo("1.24");
            assertThat(result.path("parcels").get(1).path("charge").decimalValue()).isEqualByComparingTo("1.24");
            assertThat(result.path("totalCharge").decimalValue()).isEqualByComparingTo("2.48");
            var item = indexed(result.path("shipmentRef").asText());
            assertThat(item.get("totalCharge").n()).isEqualTo("2.48");
            assertThat(item.get("parcelCount").n()).isEqualTo("2");
            assertThat(tariffs.requests()).containsExactly("GET /tariffs/TRF-ROUND", "GET /tariffs/TRF-ROUND");
        }

        @ParameterizedTest @ValueSource(strings = {"TRF-404", "TRF-503", "TRF-SLOW"})
        void retainsAndIndexesAnUnratedParcelAfterHttpFailure(String code) {
            byte[] raw = manifest("unicode", "TRF-1", code, "2.5", "0.8");
            JsonNode result = register(raw);
            JsonNode parcel = result.path("parcels").get(1);
            assertThat(result.path("parcelCount").asInt()).isEqualTo(2);
            assertThat(result.path("totalCharge").decimalValue()).isEqualByComparingTo("8.25");
            assertThat(parcel.path("rating").asText()).isEqualTo("UNRATED");
            assertThat(parcel.path("parcelNo").asInt()).isEqualTo(2);
            assertThat(parcel.path("tariffCode").asText()).isEqualTo(code);
            assertThat(parcel.path("weightKg").decimalValue()).isEqualByComparingTo("0.8");
            for (String field : List.of("serviceName", "baseFee", "pricePerKg", "fuelSurchargeRate", "charge")) {
                assertThat(parcel.has(field) && parcel.get(field).isNull()).as(field).isTrue();
            }
            assertThat(indexed(result.path("shipmentRef").asText()).get("totalCharge").n()).isEqualTo("8.25");
            assertThat(readObject(result.path("manifestKey").asText())).containsExactly(raw);
        }
    }

    @Nested @DisplayName("A — Physical raw archive and failed-write clean-up")
    class Archiving {
        @ParameterizedTest @ValueSource(strings = {"compact", "pretty", "unicode"})
        void preservesOriginalBytesThroughHttpS3AndRetrieval(String variant) {
            byte[] raw = manifest(variant, "TRF-1", "TRF-2", "2.5", "0.8");
            JsonNode result = register(raw);
            String ref = result.path("shipmentRef").asText();
            String object = result.path("manifestKey").asText();
            assertThat(object).isEqualTo("manifests/" + result.path("carrierId").asText() + "/" + ref + ".json");
            assertThat(objectKeys()).containsExactly(object);
            assertThat(indexCount()).isEqualTo(1);
            assertThat(indexed(ref).get("manifestKey").s()).isEqualTo(object);
            assertThat(readObject(object)).containsExactly(raw);
            assertThat(s3.headObject(HeadObjectRequest.builder().bucket(BUCKET).key(object).build()).contentType())
                    .isEqualTo("application/json");
            var retrieved = http.getForEntity("/shipments/" + ref + "/manifest", byte[].class);
            assertThat(retrieved.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(retrieved.getBody()).containsExactly(raw);
        }

        @Test
        void failedIndexWriteActuallyRemovesTheNewS3Object() {
            repository.failWrite = true;
            assertInternalError(post(manifest("pretty", "TRF-1", "TRF-2", "2.5", "0.8")));
            assertThat(archive.lastKey).isNotNull();
            assertThat(objectKeys()).isEmpty();
            assertThat(indexCount()).isZero();
        }

        @Test
        @DisplayName("A4 — failed registration must leave no archive, even if compensation fails")
        void failedRegistrationLeavesNoArchiveWhenCompensationFails() {
            repository.failWrite = true;
            archive.failDelete = true;
            byte[] raw = manifest("unicode", "TRF-1", "TRF-2", "2.5", "0.8");
            assertInternalError(post(raw));
            List<String> remainingObjects = objectKeys();
            System.out.printf("A4 compensation failure: objects=%s, indexCount=%d%n",
                    remainingObjects, indexCount());
            assertThat(indexCount()).isZero();
            assertThat(remainingObjects).as("A4: failed registration must leave no S3 archive").isEmpty();
        }

        @Test
        void archiveWriteFailureLeavesNeitherStoreAndDoesNotPrice() {
            archive.failWrite = true;
            assertInternalError(post(manifest("pretty", "TRF-1", "TRF-2", "2.5", "0.8")));
            assertThat(objectKeys()).isEmpty();
            assertThat(indexCount()).isZero();
            assertThat(tariffs.requests()).isEmpty();
        }
    }

    private JsonNode register(byte[] raw) {
        var result = post(raw);
        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return result.getBody();
    }

    private ResponseEntity<JsonNode> post(byte[] raw) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return http.postForEntity("/dispatch/manifests", new HttpEntity<>(raw, headers), JsonNode.class);
    }

    private void assertInternalError(ResponseEntity<JsonNode> result) {
        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(result.getBody().path("errorCode").asText()).isEqualTo("INTERNAL_ERROR");
    }

    private byte[] readObject(String object) {
        return s3.getObjectAsBytes(GetObjectRequest.builder().bucket(BUCKET).key(object).build()).asByteArray();
    }

    private List<String> objectKeys() {
        return s3.listObjectsV2(ListObjectsV2Request.builder().bucket(BUCKET).build())
                .contents().stream().map(S3Object::key).toList();
    }

    private Map<String, AttributeValue> indexed(String ref) {
        return dynamo.getItem(GetItemRequest.builder().tableName(TABLE).consistentRead(true)
                .key(Map.of("shipmentRef", AttributeValue.builder().s(ref).build())).build()).item();
    }

    private int indexCount() {
        return dynamo.scan(ScanRequest.builder().tableName(TABLE).consistentRead(true).build()).count();
    }

    private byte[] manifest(String variant, String first, String second, String weight1, String weight2) {
        String notes = variant.equals("unicode") ? "运单 — café  保留" : "preserve  spaces";
        String json = """
                {
                  "manifestNo":"%s",
                  "carrier":{"carrierId":"%s","name":"Test carrier","contactEmail":"ops@example.org"},
                  "dispatchDate":"2026-11-20","originWarehouse":"EDI-01",
                  "parcels":[{"tariffCode":"%s","weightKg":%s},{"tariffCode":"%s","weightKg":%s}],
                  "carrierInternalNotes":"%s","unknown":{"keep":true}
                }
                """.formatted(UUID.randomUUID(), UUID.randomUUID(), first, weight1, second, weight2, notes);
        if (variant.equals("compact")) json = json.replace("\n", "").replace("  ", "");
        return json.getBytes(StandardCharsets.UTF_8);
    }

    private AttributeDefinition attribute(String name) {
        return AttributeDefinition.builder().attributeName(name).attributeType(ScalarAttributeType.S).build();
    }

    private KeySchemaElement key(String name, KeyType type) {
        return KeySchemaElement.builder().attributeName(name).keyType(type).build();
    }

    private GlobalSecondaryIndex index(String name, KeySchemaElement... keys) {
        return GlobalSecondaryIndex.builder().indexName(name).keySchema(keys)
                .projection(Projection.builder().projectionType(ProjectionType.ALL).build()).build();
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FailureControls {
        @Bean @Primary
        ControlledArchive controlledArchive(S3ManifestArchive delegate) { return new ControlledArchive(delegate); }
        @Bean @Primary
        ControlledRepository controlledRepository(DynamoShipmentRepository delegate) { return new ControlledRepository(delegate); }
    }

    static class ControlledArchive implements ManifestArchive {
        private final ManifestArchive delegate;
        volatile boolean failWrite, failDelete;
        volatile String lastKey;
        ControlledArchive(ManifestArchive delegate) { this.delegate = delegate; }
        public void archive(String key, byte[] raw) {
            lastKey = key;
            if (failWrite) throw new IllegalStateException("controlled archive write failure");
            delegate.archive(key, raw);
        }
        public Optional<byte[]> fetch(String key) { return delegate.fetch(key); }
        public void remove(String key) {
            if (failDelete) throw new IllegalStateException("controlled archive delete failure");
            delegate.remove(key);
        }
    }

    static class ControlledRepository implements ShipmentRepository {
        private final ShipmentRepository delegate;
        volatile boolean failWrite, failDelete;
        ControlledRepository(ShipmentRepository delegate) { this.delegate = delegate; }
        public void put(ShipmentItem item) {
            if (failWrite) throw new IllegalStateException("controlled index write failure");
            delegate.put(item);
        }
        public Optional<ShipmentItem> get(String ref) { return delegate.get(ref); }
        public boolean manifestExists(String number) { return delegate.manifestExists(number); }
        public List<ShipmentItem> listByCarrier(String carrier) { return delegate.listByCarrier(carrier); }
        public void remove(String ref) {
            if (failDelete) throw new IllegalStateException("controlled index delete failure");
            delegate.remove(ref);
        }
    }
}
