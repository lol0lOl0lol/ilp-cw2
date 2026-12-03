# LO2 Test Plan

## 1. Priority and Test Plan

### Priority

Nothing in the project is directly related to, and should be prioritised because safety considerations. For better development, I prioritise `ChargeCalculator` because incorrect parcel charges affect shipment  totals, and its limited dependencies allow errors to be identified in isolation. Then, for archiving, changed or orphaned manifests undermine the original records, so byte preservation and failed-write clean-up receive priority.

### 1.1 Shipment Charge Calculation

I use a bottom-up approach, starting with `ChargeCalculator`, then
`ShipmentRegistrationService`, which uses the calculator, and finally system behaviour through HTTP requests.

**Unit:** `ChargeCalculatorTest` checks representative calculations and rounding boundaries against independent expected values (R-C1/R-Q1). `ShipmentRegistrationServiceTest` checks totals, counts and mixed/all-`UNRATED` shipments (R-C2/R-C3); client/mapper tests provide supporting component checks.

**Integration:** `TariffHttpIntegrationTest` connects the real client, configuration and mapper, using JUnit methods as drivers and a controlled HTTP tariff stub. I check mapped values and HTTP error/timeout outcomes.

**System:** Through real HTTP and LocalStack, I check POST charges, totals/counts and `UNRATED` fields against expectations and stored values. The timing tests also check summary GET amounts/counts.

### 1.2 Raw Manifest Archiving and Retrieval

I organise these checks around the thread-based approach: archiving a manifest,
writing its index and retrieving the original bytes form one user-visible feature.
I check individual components before checking this chain through HTTP.

**Unit:** `S3ManifestArchiveTest` and `DynamoShipmentRepositoryTest` check bytes,
object metadata and index arguments (R-A1/R-A2). Registration and query service
tests check ordering, compensating removal and retrieval/missing-resource
exceptions (R-A2–R-A4).

**Integration:** `ShipmentApiIntegrationTest` connects MVC handling, services and
in-memory storage through MockMvc. I check that raw bytes, `manifestKey`, indexed
values and retrieval agree.

**System:** `ManifestWorkflowSystemTest` uses real HTTP and LocalStack to check
stored objects/index entries and byte-for-byte retrieval. Failed index writes
should return 500 with no orphaned archive, including when cleanup fails (R-A4).

### 1.3 Shared Prerequisites, Process and Risk

These are verification activities for an existing application. Following Chapter 20, I organise activities around their dependencies: define expected results, test components, connect them and run system checks, reviewing findings to refine the plan.

During the process, there are some testing tools I can use. E.g. stub from Mockito, coverage from JaCoCo, and assertions from AssertJ are used as instrumentation. 

For R-Q2, POST and both GET operations are measured using the workload and 100 ms criterion in the [timing plan](Q2-timing-plan.md). While timing, JaCoCo should be disabled to avoid probe overhead. Source inspection checks separated responsibilities and replaceable dependencies against the [R-Q3 criteria](Q3-inspection.md#criteria-evidence-and-findings).

## 2. Instrumentation

### 2.1 Shipment Charge Calculation

Returned values support independent amount assertions. Mockito `ArgumentCaptor`
exposes repository arguments, including total/count. Mocks, fixtures and the tariff
stub are scaffolding. Added `System.nanoTime()` measurements save HTTP times in
CSV/JSON. JaCoCo collects execution coverage separately.

### 2.2 Raw Manifest Archiving and Retrieval

Captured SDK requests expose keys, content type, bytes and index attributes.
System helpers read actual objects/items; diagnostic output records residual keys
and index count after compensation failure. Failure controls and isolated resources
are scaffolding. Observation is test-side or reuses existing interfaces; business
source has no added diagnostic logging.

## 3. Evaluation

### 3.1 Evaluation of the Testing Plan

The plan checks the two testing areas at three levels, using independent amount and byte oracles. Isolated tests help locate faults; connected tests check whether component contracts and stored effects agree. It includes abnormal outcomes as well as
successful requests.

However, R-A3's missing-resource behaviour has unit exception checks but no dedicated real-HTTP 404 case. Timing covers only two input sizes and concurrency 1, so it gives limited evidence about other workloads. System execution also depends on Docker/LocalStack being available. LocalStack emulates S3 and DynamoDB, so results may differ from the real services. 

The tests focus on selected functional areas within larger use cases. Passing these tests does not establish the correctness of an entire use case, such as shipment registration. 

These limitations prevent a claim of complete testing, even if every planned assertion passes. 

### 3.2 Evaluation of the Instrumentation

Parameter capture shows what reached a mock, not persistence. Direct reads and correlated keys expose storage effects; diagnostic output exposes residual state. An operation trace could help if current outputs became insufficient.

The current timer cannot separate dependency costs; phase timings could help investigate slow registrations. Coverage from JaCoCo cannot represent correctness. And again, limitations in emulations of LocalStack.

## Supporting Documents and Evidence

- [Timing test plan](Q2-timing-plan.md)
- [Structural coverage scope and criteria](structural-coverage-plan.md)
- [Maintainability and testability inspection](Q3-inspection.md)
- [Functional and coverage results](test-results/2026-12-02-ca-functional-01/RESULTS.md)
- [System timing results](test-results/2026-12-02-ca-timing-01/RESULTS.md)
- [Original baseline](baseline/2026-12-01-java21/RESULTS.md)
