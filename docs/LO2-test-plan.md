# LO2 Test Plan

References follow the [current requirement numbering](LO1-selected-requirements.md). R-C4/R-C5 describe tariff and calculator interactions; R-A3/R-A4 describe storage coordination and retrieval.

## 1. Priority and Test Plan

### Priority

Within the selected testing scope, I have not identified any direct safety concerns. I prioritise `ChargeCalculator` because incorrect parcel charges affect shipment totals, and its limited dependencies allow errors to be identified in isolation. For archiving, changed or orphaned manifests undermine the original records, so byte preservation and failed-write clean-up receive priority.

### 1.1 Shipment Charge Calculation

I use a bottom-up approach, starting with `ChargeCalculator`, then
`ShipmentRegistrationService`, which uses the calculator, and finally system behaviour through HTTP requests.

**Unit:** `ChargeCalculatorTest` checks representative calculations and rounding boundaries against independent expected values (R-C1/R-Q1). `ShipmentRegistrationServiceTest` checks totals, counts and mixed/all-`UNRATED` shipments (R-C2/R-C3); client/mapper tests provide supporting component checks.

**Integration:** `TariffHttpIntegrationTest` connects the real client, configuration and mapper, using JUnit methods as drivers and a controlled HTTP tariff stub. I check mapped values and HTTP error/timeout outcomes (R-C4). The registration service tests use the real calculator to check the registration–calculator interaction (R-C5).

**System:** Through real HTTP and LocalStack, I check POST charges, totals/counts and `UNRATED` fields against expectations and stored values. The timing tests also check summary GET amounts/counts.

### 1.2 Raw Manifest Archiving and Retrieval

I organise these checks around the thread-based approach: archiving a manifest,
writing its index and retrieving the original bytes form one user-visible feature.
I check individual components before checking this chain through HTTP.

**Unit:** `S3ManifestArchiveTest` and `DynamoShipmentRepositoryTest` check bytes,
object metadata and index arguments (R-A1/R-A2). Registration and query service
tests check ordering, compensating removal and retrieval/missing-resource
exceptions (R-A2/R-A5/R-A6).

**Integration:** `ShipmentApiIntegrationTest` connects MVC handling, services and
in-memory storage through MockMvc. I check that raw bytes, `manifestKey`, indexed
values and retrieval agree (R-A3/R-A4).

**System:** `ManifestWorkflowSystemTest` uses real HTTP and LocalStack to check
stored objects/index entries and byte-for-byte retrieval. Failed index writes
should return 500 with no orphaned archive, including when cleanup fails (R-A6).

### 1.3 Shared Prerequisites and Process

The ILP CW2 implementation already exists. I prepare test inputs, independent expected results and fixtures, then run unit, integration and system checks, reviewing findings to refine the plan.

Unit checks need the relevant classes, test inputs and independent expected results; service checks also need mocks for tariff and storage collaborators. Integration checks need the connected components and a controlled tariff server or configured in-memory storage. System checks need the running ILP CW2 service, Docker/LocalStack, configured endpoints, and test S3 buckets and DynamoDB tables. Test data and resources need to be isolated so runs do not affect each other.

**Branch coverage criterion:** Each branch relevant to the selected Calculation and Archiving requirements must be executed at least once. The target is 100% coverage of these in-scope branch outcomes; it does not mean that all seven reporting classes have already reached 100%.

**Coverage plan:** I collect JaCoCo data across the fixed seven classes while running the functional unit, integration and system tests. I check parcel iteration, charge/response availability, rating and record-existence decisions, then review missed outcomes against the selected requirements. Supporting duplicate checks and carrier listing stay visible in the report, with their scope explained; the full reporting denominator stays unchanged. The reporting classes are listed in the [coverage scope](LO3-testing-results-and-evaluations.md#33-structural-coverage).

Functional checks compare amounts with independent expected values, retrieved manifests with the original bytes, and failure responses with the required storage state. For R-Q2, POST and both GET operations use the workload and 100 ms criterion in the [timing plan](timing-test-plan.md). Timing runs separately, with JaCoCo disabled to avoid probe overhead. Source inspection checks separated responsibilities in the [calculation code](../src/main/java/de/campusshop/dispatch/service/ChargeCalculator.java#L16-L20) and replaceable dependencies in the [service constructor](../src/main/java/de/campusshop/dispatch/service/ShipmentRegistrationService.java#L46-L54).

## 2. Instrumentation

### 2.1 Shipment Charge Calculation

I compare returned amounts with independent expected values using AssertJ. Mockito
`ArgumentCaptor` exposes repository arguments, including total/count, in the
[`ShipmentRegistrationServiceTest`](../src/test/java/de/campusshop/dispatch/unit/service/ShipmentRegistrationServiceTest.java).
Mocks, fixtures and the tariff stub are scaffolding: they let me control collaborators
and test components in isolation. Timing helpers use `System.nanoTime()` to measure
HTTP response times and save them in CSV/JSON, while the JaCoCo agent collects
execution coverage in a separate run.

### 2.2 Raw Manifest Archiving and Retrieval

Captured SDK requests expose keys, content type and bytes in the
[`S3ManifestArchiveTest`](../src/test/java/de/campusshop/dispatch/unit/repository/S3ManifestArchiveTest.java),
and index attributes in the
[`DynamoShipmentRepositoryTest`](../src/test/java/de/campusshop/dispatch/unit/repository/DynamoShipmentRepositoryTest.java).
System helpers read actual objects/items; diagnostic output records residual keys
and index count after compensation failure in the
[`ManifestWorkflowSystemTest`](../src/test/java/de/campusshop/dispatch/system/ManifestWorkflowSystemTest.java).
Failure controls and isolated resources are scaffolding. These observations use
test-side code or existing interfaces; the business source has no added diagnostic logging.

## 3. Evaluation

### 3.1 Evaluation of the Testing Plan

The plan connects the selected requirements to unit, integration and system checks. Independent amount and byte oracles help avoid repeating implementation assumptions. It includes successful and abnormal outcomes, and storage-state checks go beyond checking mock calls.

But R-A5 has unit exception checks without a dedicated real-HTTP 404 case. That case would strengthen the system checks. Timing covers only two input sizes at concurrency 1, so it gives limited evidence about other workloads.

System checks depend on Docker/LocalStack and correct configuration. Checking the environment early reduces the risk of these activities being blocked. Unit and controlled integration checks can proceed if the system environment is unavailable, but they cannot replace the missing system evidence. Shared host load can affect timing, so I run timing separately and record the measurement conditions. LocalStack results may differ from the real services.

The selected areas are parts of larger use cases. Even if every planned check passes, the plan does not establish the correctness of complete registration and query processes.

### 3.2 Evaluation of the Instrumentation

Returned amounts, captured arguments and direct byte/state reads provide the observations needed for the selected checks. Parameter capture shows what reached a collaborator; direct storage reads check the resulting effects. Matching keys connect the archive and index evidence, while diagnostic output helps inspect residual objects.

These checks use test-side observations and existing interfaces, so additional production logging is not needed for their current assertions. But final-state observations cannot reconstruct the complete sequence of a failed request. An operation trace could help if the existing evidence cannot explain that sequence.

The timer measures the complete HTTP response but cannot separate application and dependency costs. Phase timings could help investigate slow requests. Assertions and fixture work are outside the timed interval, and JaCoCo is disabled during timing to limit measurement overhead.

JaCoCo shows execution coverage, not whether assertions detect incorrect behaviour. It also does not count exception handling as branches, so explicit failure checks remain necessary.

## Supporting Documents and Evidence

- [Timing test plan](timing-test-plan.md)
- [Structural coverage scope and criteria](LO3-testing-results-and-evaluations.md#33-structural-coverage)
- [Service dependencies](../src/main/java/de/campusshop/dispatch/service/ShipmentRegistrationService.java#L46-L54)
- [Functional and coverage results](test-results/2026-12-02-ca-functional-01/RESULTS.md)
- [System timing results](test-results/2026-12-02-ca-timing-01/RESULTS.md)
- [Original baseline](baseline/2026-12-01-java21/RESULTS.md)
