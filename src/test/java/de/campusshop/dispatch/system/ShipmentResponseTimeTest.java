package de.campusshop.dispatch.system;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.campusshop.dispatch.support.ControlledTariffServer;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;

/** Q2: real HTTP, controlled HTTP tariffs and real SDK access to LocalStack. */
@Tag("timing")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@EnabledIfEnvironmentVariable(named = "ST_INTEGRATION_AWS_ENDPOINT", matches = ".+")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DisplayName("Q2 — response times for the selected C/A/D workflow")
class ShipmentResponseTimeTest {
    private static final int WARM_UP = 5;
    private static final int SAMPLES = 30;
    private static final long LIMIT_NANOS = 100_000_000L;
    private static final String SUFFIX = UUID.randomUUID().toString().replace("-", "");
    private static final String BUCKET = "st-timing-" + SUFFIX;
    private static final String TABLE = "st-timing-" + SUFFIX;
    private static ControlledTariffServer tariffs;
    private static final Path OUTPUT = Path.of("target", "timing-results");

    @LocalServerPort private int port;
    @Autowired private S3Client s3;
    @Autowired private DynamoDbClient dynamo;
    @Autowired private ObjectMapper mapper;
    private HttpClient client;

    private static synchronized ControlledTariffServer tariffServer() {
        if (tariffs == null) tariffs = new ControlledTariffServer();
        return tariffs;
    }

    @DynamicPropertySource
    static void configuration(DynamicPropertyRegistry properties) {
        properties.add("dispatch.aws.endpoint", () -> System.getenv("ST_INTEGRATION_AWS_ENDPOINT"));
        properties.add("dispatch.aws.region", () -> "eu-central-1");
        properties.add("dispatch.aws.access-key", () -> "test");
        properties.add("dispatch.aws.secret-key", () -> "test");
        properties.add("dispatch.archive.bucket", () -> BUCKET);
        properties.add("dispatch.shipments.table", () -> TABLE);
        properties.add("tariff-service.mode", () -> "rest");
        properties.add("tariff-service.url", tariffServer()::baseUrl);
        properties.add("tariff-service.timeout-ms", () -> 250);
    }

    @BeforeAll
    void provisionResourcesAndRecordConditions() throws IOException {
        if (ManagementFactory.getRuntimeMXBean().getInputArguments().stream()
                .anyMatch(argument -> argument.contains("jacoco"))) {
            throw new IllegalStateException("Run timing separately from coverage instrumentation.");
        }
        Files.createDirectories(OUTPUT);
        client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
                .version(HttpClient.Version.HTTP_1_1).build();
        mapper.writeValue(OUTPUT.resolve("conditions.json").toFile(), Map.ofEntries(
                Map.entry("startedUtc", Instant.now().toString()),
                Map.entry("javaVersion", System.getProperty("java.version")),
                Map.entry("jvmArguments", ManagementFactory.getRuntimeMXBean().getInputArguments()),
                Map.entry("availableProcessors", Runtime.getRuntime().availableProcessors()),
                Map.entry("maxHeapBytes", Runtime.getRuntime().maxMemory()),
                Map.entry("awsEndpoint", System.getenv("ST_INTEGRATION_AWS_ENDPOINT")),
                Map.entry("warmUpPerWorkload", WARM_UP), Map.entry("measuredPerWorkload", SAMPLES),
                Map.entry("limitMs", 100), Map.entry("concurrency", 1),
                Map.entry("tariffMode", "controlled loopback HTTP, immediate successful TRF-ROUND responses"),
                Map.entry("boundary", "HttpClient.send to full response body; fixtures and assertions excluded")));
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

    @ParameterizedTest @ValueSource(ints = {1, 10})
    void registrationResponsesMeetTheLimit(int parcels) throws Exception { measure(Operation.REGISTER, parcels); }

    @ParameterizedTest @ValueSource(ints = {1, 10})
    void summaryResponsesMeetTheLimit(int parcels) throws Exception { measure(Operation.SUMMARY, parcels); }

    @ParameterizedTest @ValueSource(ints = {1, 10})
    void originalManifestResponsesMeetTheLimit(int parcels) throws Exception { measure(Operation.MANIFEST, parcels); }

    @ParameterizedTest @ValueSource(ints = {1, 10})
    void deletionResponsesMeetTheLimit(int parcels) throws Exception { measure(Operation.DELETE, parcels); }

    private void measure(Operation operation, int parcelCount) throws Exception {
        String name = operation.name().toLowerCase(Locale.ROOT) + "-" + parcelCount;
        List<Sample> samples = new ArrayList<>();
        List<String> functionalFailures = new ArrayList<>();
        try {
            for (int iteration = 0; iteration < WARM_UP + SAMPLES; iteration++) {
                byte[] raw = manifest(parcelCount);
                String ref = operation == Operation.REGISTER ? null : registerFixture(raw, parcelCount);
                HttpRequest request = switch (operation) {
                    case REGISTER -> request("/dispatch/manifests").header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofByteArray(raw)).build();
                    case SUMMARY -> request("/shipments/" + ref).GET().build();
                    case MANIFEST -> request("/shipments/" + ref + "/manifest").GET().build();
                    case DELETE -> request("/shipments/" + ref).DELETE().build();
                };
                long start = System.nanoTime();
                HttpResponse<byte[]> response;
                try {
                    response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
                } catch (IOException | InterruptedException error) {
                    samples.add(new Sample(iteration, iteration < WARM_UP, raw.length,
                            System.nanoTime() - start, -1, error.getClass().getSimpleName()));
                    throw error; // Preserve the error and all samples collected so far.
                }
                long elapsed = System.nanoTime() - start;
                String outcome = "OK";
                try {
                    verify(operation, response, raw, parcelCount);
                } catch (AssertionError | IOException error) {
                    outcome = "FUNCTIONAL_FAILURE";
                    functionalFailures.add("iteration " + iteration + ": " + error.getMessage());
                    Files.write(OUTPUT.resolve(name + "-" + iteration + "-failed-response.bin"), response.body());
                }
                samples.add(new Sample(iteration, iteration < WARM_UP, raw.length,
                        elapsed, response.statusCode(), outcome));
                // No assertion/cleanup or fixture time is included in the HTTP measurement.
                if (operation == Operation.REGISTER && response.statusCode() == 201) {
                    ref = mapper.readTree(response.body()).path("shipmentRef").asText();
                }
                if (ref != null) {
                    if (operation == Operation.DELETE && response.statusCode() == 204) {
                        assertThat(client.send(request("/shipments/" + ref).GET().build(),
                                HttpResponse.BodyHandlers.discarding()).statusCode()).isEqualTo(404);
                    } else {
                        assertThat(client.send(request("/shipments/" + ref).DELETE().build(),
                                HttpResponse.BodyHandlers.discarding()).statusCode()).isEqualTo(204);
                    }
                }
            }
        } finally {
            writeSamples(name, samples);
        }
        long exceeded = samples.stream().filter(sample -> !sample.warmUp && sample.nanos > LIMIT_NANOS).count();
        assertThat(functionalFailures).as("Functional failures; see %s.csv", name).isEmpty();
        assertThat(exceeded).as("Q2: every measured response must be <= 100 ms; see %s.csv", name).isZero();
    }

    private void verify(Operation operation, HttpResponse<byte[]> response, byte[] raw, int count) throws IOException {
        assertThat(response.statusCode()).isEqualTo(operation == Operation.REGISTER ? 201
                : operation == Operation.DELETE ? 204 : 200);
        if (operation == Operation.MANIFEST) {
            assertThat(response.body()).containsExactly(raw);
        } else if (operation == Operation.DELETE) {
            assertThat(response.body()).isEmpty();
        } else {
            JsonNode result = mapper.readTree(response.body());
            assertThat(result.path("parcelCount").asInt()).isEqualTo(count);
            assertThat(result.path("totalCharge").decimalValue())
                    .isEqualByComparingTo(new BigDecimal("1.24").multiply(BigDecimal.valueOf(count)));
        }
    }

    private String registerFixture(byte[] raw, int count) throws Exception {
        var response = client.send(request("/dispatch/manifests").header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(raw)).build(), HttpResponse.BodyHandlers.ofByteArray());
        verify(Operation.REGISTER, response, raw, count);
        return mapper.readTree(response.body()).path("shipmentRef").asText();
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).timeout(Duration.ofSeconds(30));
    }

    private void writeSamples(String name, List<Sample> samples) throws IOException {
        List<String> rows = new ArrayList<>();
        rows.add("iteration,phase,manifest_bytes,elapsed_ns,status,outcome,within_100_ms");
        for (Sample sample : samples) {
            rows.add(sample.iteration + "," + (sample.warmUp ? "warmup" : "measured") + "," + sample.bytes
                    + "," + sample.nanos + "," + sample.status + "," + sample.outcome
                    + "," + (sample.nanos <= LIMIT_NANOS));
        }
        Files.write(OUTPUT.resolve(name + ".csv"), rows, StandardCharsets.UTF_8);
        long[] measured = samples.stream().filter(sample -> !sample.warmUp).mapToLong(sample -> sample.nanos).sorted().toArray();
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("workload", name);
        summary.put("measuredCount", measured.length);
        summary.put("expectedMeasuredCount", SAMPLES);
        summary.put("complete", measured.length == SAMPLES);
        summary.put("over100Ms", Arrays.stream(measured).filter(value -> value > LIMIT_NANOS).count());
        summary.put("recordedNonOkOutcomes", samples.stream().filter(sample -> !sample.outcome.equals("OK")).count());
        if (measured.length > 0) {
            summary.put("meanMs", Arrays.stream(measured).average().orElseThrow() / 1_000_000.0);
            summary.put("medianMs", (measured[(measured.length - 1) / 2] / 2.0 + measured[measured.length / 2] / 2.0) / 1_000_000.0);
            summary.put("p95MsNearestRank", measured[(int) Math.ceil(measured.length * 0.95) - 1] / 1_000_000.0);
            summary.put("maxMs", measured[measured.length - 1] / 1_000_000.0);
        }
        mapper.writeValue(OUTPUT.resolve(name + "-summary.json").toFile(), summary);
    }

    private byte[] manifest(int count) {
        String parcel = "{\"tariffCode\":\"TRF-ROUND\",\"weightKg\":0.5}";
        return ("{\"manifestNo\":\"" + UUID.randomUUID() + "\",\"carrier\":{\"carrierId\":\"" + UUID.randomUUID()
                + "\",\"name\":\"Timing fixture\",\"contactEmail\":\"ops@example.org\"},"
                + "\"dispatchDate\":\"2026-12-02\",\"originWarehouse\":\"EDI-01\",\"parcels\":["
                + String.join(",", Collections.nCopies(count, parcel)) + "]}").getBytes(StandardCharsets.UTF_8);
    }

    @AfterEach
    void cleanFixtures() {
        for (var item : dynamo.scanPaginator(ScanRequest.builder().tableName(TABLE).consistentRead(true).build()).items()) {
            dynamo.deleteItem(DeleteItemRequest.builder().tableName(TABLE)
                    .key(Map.of("shipmentRef", item.get("shipmentRef"))).build());
        }
        for (var page : s3.listObjectsV2Paginator(ListObjectsV2Request.builder().bucket(BUCKET).build())) {
            for (var object : page.contents()) {
                s3.deleteObject(DeleteObjectRequest.builder().bucket(BUCKET).key(object.key()).build());
            }
        }
        tariffs.clearRequests();
    }

    @AfterAll
    void removeResources() {
        try {
            dynamo.deleteTable(DeleteTableRequest.builder().tableName(TABLE).build());
            s3.deleteBucket(DeleteBucketRequest.builder().bucket(BUCKET).build());
        } finally {
            client.close();
            tariffs.close();
        }
    }

    private static AttributeDefinition attribute(String name) {
        return AttributeDefinition.builder().attributeName(name).attributeType(ScalarAttributeType.S).build();
    }
    private static KeySchemaElement key(String name, KeyType type) {
        return KeySchemaElement.builder().attributeName(name).keyType(type).build();
    }
    private static GlobalSecondaryIndex index(String name, KeySchemaElement... schema) {
        return GlobalSecondaryIndex.builder().indexName(name).keySchema(schema)
                .projection(Projection.builder().projectionType(ProjectionType.ALL).build()).build();
    }
    private enum Operation { REGISTER, SUMMARY, MANIFEST, DELETE }
    private record Sample(int iteration, boolean warmUp, int bytes, long nanos, int status, String outcome) { }
}
