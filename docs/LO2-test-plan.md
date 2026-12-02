# LO2 Test Plan

This plan covers Shipment Charge Calculation and Raw Manifest Archiving and
Retrieval, following the [LO1 Selected Requirements](LO1-selected-requirements.md).
Bracketed prompts are placeholders to be replaced as each section is agreed.

## 1. Testing Plan

### Testing Strategies

**Shipment Charge Calculation**

I test Shipment Charge Calculation using a bottom-up approach, starting with
`ChargeCalculator`, then `ShipmentRegistrationService`, which uses the calculator,
and finally system behaviour through HTTP requests.

**Raw Manifest Archiving and Retrieval**

[To write: describe the thread-based approach to archiving, indexing and retrieval.]

**Priorities, Prerequisites and Process**

[To write briefly: state the initial priorities, required environment and execution
sequence; place the activities in the chosen lifecycle and identify execution risks.
Explain the reasons for prioritisation in Section 3.1.]

### 1.1 Unit Testing

#### Shipment Charge Calculation

**`ChargeCalculatorTest`**

[To write: R-C1/R-Q1; equivalence partitioning, rounding boundaries, final rounding
and independently calculated expected results.]

**`ShipmentRegistrationServiceTest`**

[To write: R-C2/R-C3; totals/counts, mixed and entirely UNRATED shipments, returned
fields and data passed to the repository. Briefly identify supporting component tests.]

#### Raw Manifest Archiving and Retrieval

[To write: identify the relevant checks in `S3ManifestArchiveTest`,
`DynamoShipmentRepositoryTest`, `ShipmentRegistrationServiceTest` and
`ShipmentQueryServiceTest`; cover R-A1–R-A4 without repeating the C discussion.]

### 1.2 Integration Testing

#### Shipment Charge Calculation

[To write in about 4–5 sentences: controlled tariff HTTP responses; real client,
configuration and mapper; parameter meanings/precision and failure propagation;
identify the driver and stub briefly.]

#### Raw Manifest Archiving and Retrieval

[To write in about 4–5 sentences: MockMvc/controller/service interactions with
in-memory archive/index implementations; raw bytes, manifestKey and retrieval.
Reserve real application HTTP and LocalStack checks for the system section.]

### 1.3 System Testing

#### POST — Registration

[To write: real HTTP registration; charges, total/count, UNRATED handling, actual
archive/index effects and the R-A4 failure-state oracle.]

#### GET — Summary and Raw Manifest Retrieval

[To write: returned summary values, exact raw bytes and missing-record/archive
responses, using independently defined expected results.]

#### Response-Time Testing

[To write: R-Q2; POST and both GET operations, measurement boundary and acceptance
criterion. Link the timing plan for workload and sampling details.]

## 2. Instrumentation

### 2.1 Shipment Charge Calculation

[To write: reused outputs and added observations for amounts, states, totals,
repository arguments, elapsed time and executed branches. Identify drivers,
stubs/mocks and fixtures, distinguishing scaffolding from instrumentation.]

### 2.2 Raw Manifest Archiving and Retrieval

[To write: byte comparisons, archive keys, direct storage reads and residual-state
output; controlled failures and isolated resources. Explain what is existing
visibility and what was added. Retain A4 compensating removal and fixture cleanup.]

## 3. Evaluation

### 3.1 Evaluation of the Testing Plan

I prioritise `ChargeCalculator` because incorrect parcel charges affect shipment
totals, and its limited dependencies allow calculation and rounding errors to be
identified in isolation.

[To write: explain A's priorities; evaluate coverage of requirements, sequence,
prerequisites, risks and oracle quality. Identify strengths, omissions and justified
improvements, using actual evidence where available.]

### 3.2 Evaluation of the Instrumentation

[To write: adequacy of visible information, correlation to each operation,
repeatability, overhead and blind spots; distinguish mock calls from actual
storage effects and the local environment from production behaviour.]

## Supporting Documents and Evidence

- [Timing test plan](Q2-timing-plan.md)
- [Structural coverage scope and criteria](structural-coverage-plan.md)
- [Maintainability and testability inspection](Q3-inspection.md)
- [Functional and coverage results](test-results/2026-12-02-ca-functional-01/RESULTS.md)
- [System timing results](test-results/2026-12-02-ca-timing-01/RESULTS.md)
- [Original baseline](baseline/2026-12-01-java21/RESULTS.md)
