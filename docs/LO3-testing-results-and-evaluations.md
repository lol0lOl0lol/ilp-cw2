# LO3 Testing Results and Evaluations

This document records how the [LO2 Test Plan](LO2-test-plan.md) was applied to
Shipment Charge Calculation and Raw Manifest Archiving and Retrieval. Results
refer to the saved executions on 2 December 2026. Requirement references use the
[current numbering](LO1-selected-requirements.md); the source and saved reports
retain their original labels. R-C4/R-C5 and R-A3/R-A4 identify the derived integration requirements.

## 1. Applied Testing Techniques

### 1.1 Shipment Charge Calculation

[`ChargeCalculatorTest`](../src/test/java/de/campusshop/dispatch/unit/service/ChargeCalculatorTest.java)
uses equivalence partitioning to select representative combinations of `baseFee`,
`pricePerKg`, `fuelSurchargeRate` and `weightKg`. Cases include zero/non-zero
weight-based fees and surcharges; expected amounts are independently calculated
literals, rather than another call to the calculator.

Boundary tests check below, at and above half-cent thresholds: for example,
`4.504`, `4.505` and `4.506` should produce `4.50`, `4.51` and `4.51`.
`4.995 → 5.00` checks a carry. Other cases check fractional weights, two-decimal
output and rounding after the whole formula: `1.3574 → 1.36`, where premature
rounding would produce `1.35`.

[`ShipmentRegistrationServiceTest`](../src/test/java/de/campusshop/dispatch/unit/service/ShipmentRegistrationServiceTest.java)
checks individually rounded totals, mixed/all-`UNRATED` shipments, counts,
returned fields and captured repository arguments. It uses the real calculator,
providing evidence for R-C5; tariff/storage collaborators are mocked. At integration level,
[`TariffHttpIntegrationTest`](../src/test/java/de/campusshop/dispatch/integration/TariffHttpIntegrationTest.java)
connects the real client, configuration and mapper to a controlled HTTP stub;
paths and mapped values are checked, with 404, 503 and delayed responses exercising
unavailable-tariff outcomes (R-C4). System checks follow these values through POST
responses and the LocalStack index.

### 1.2 Raw Manifest Archiving and Retrieval

Unit tests capture SDK arguments and check ordering, retrieval exceptions and
cleanup calls. [`ShipmentApiIntegrationTest`](../src/test/java/de/campusshop/dispatch/integration/ShipmentApiIntegrationTest.java)
connects MVC handling, services and in-memory storage through MockMvc; this does
not use an external application HTTP socket. The write/read interactions provide
evidence for R-A3/R-A4.

[`ManifestWorkflowSystemTest`](../src/test/java/de/campusshop/dispatch/system/ManifestWorkflowSystemTest.java)
uses real HTTP and LocalStack. Compact, formatted and Unicode manifests are
compared byte-for-byte after storage and retrieval, including unknown fields.
Direct SDK reads check object keys, content type and corresponding index entries.
Injected archive/index/cleanup failures check error responses and residual state.

The planned component and HTTP approaches were implemented, but R-A5 still lacks
a dedicated real-HTTP missing-resource 404 case. Query unit tests cover the
corresponding exceptions; that does not establish the HTTP outcome.

### 1.3 Timing, Structural Testing and Inspection

[`ShipmentResponseTimeTest`](../src/test/java/de/campusshop/dispatch/system/ShipmentResponseTimeTest.java)
measures POST, summary GET and raw-manifest GET for 1 and 10 parcels. Each workload
has 5 warm-ups and 30 measurements; functional assertions are outside the timer.
The run excludes JaCoCo to avoid probe overhead.

JaCoCo records line and branch execution for the fixed seven-class scope.
The feature-based review uses a **10/10** branch execution target for Calculation
and Archiving, while retaining all 16 outcomes in the full report.
Failure-injection tests also check exception paths, which its branch counter does
not measure. Inspection of the [calculation code](../src/main/java/de/campusshop/dispatch/service/ChargeCalculator.java#L16-L20) and [service constructor](../src/main/java/de/campusshop/dispatch/service/ShipmentRegistrationService.java#L46-L54) assesses R-Q3's separated
responsibilities and replaceable dependencies. This is an AI-assisted individual
inspection, not an independent peer review.

## 2. Evaluation Criteria for Testing Adequacy

Following Chapter 9, I use test obligations to describe what a thorough test set
should exercise. These are rules for checking the test set, not a proof that the
software is correct. The mapping below reviews the existing tests; it does not
claim that this detailed inventory was written before execution.

### 2.1 Test Obligations and Their Sources

- **Calculation requirements**

  Exercise selected fee/surcharge combinations,
  rounding boundaries, rounded-parcel totals and rated/mixed/all-unrated shipments.
  Check independent amounts and required fields.

  JUnit 5 runs the cases; AssertJ
  checks amounts, scale and fields; parameter capture checks repository arguments.

  <br>

- **Archiving and interaction requirements**

  Exercise original-byte preservation,
  archive/index agreement, retrieval and selected write/cleanup failures. Check
  the response and stored state.

  Controlled tariff/storage collaborators and
  Mockito provide scaffolding. Captured SDK arguments, direct storage reads and
  AssertJ expose and check the effects.

  <br>

- **Production code**

  Execute the ten identified branch outcomes mapped to
  Calculation and Archiving at least once: target **10/10**. The six supporting
  outcomes remain in the full report, but **16/16** is not required for this
  focused target.

  JaCoCo measures executed outcomes; the branch inventory in
  Section 3.3 explains scope and missed outcomes, including supporting decisions
  within the same methods.

  <br>

- **Response-time requirement**

  Exercise POST, summary GET and raw-manifest GET
  with 1 and 10 parcels, using the specified warm-up and sampling. Each of the
  30 measured responses per workload must be valid and take at most 100 ms.

  `System.nanoTime()` and saved CSV/JSON measure elapsed time; functional
  assertions check validity outside the timer.

  <br>

- **Qualitative requirement R-Q3**

  Inspect separated responsibilities and
  replaceable dependencies.

  Source inspection uses the [calculation code](../src/main/java/de/campusshop/dispatch/service/ChargeCalculator.java#L16-L20) and [service constructor](../src/main/java/de/campusshop/dispatch/service/ShipmentRegistrationService.java#L46-L54);
  it is a qualitative assessment, not a passed executable test.

### 2.2 Coverage and Satisfaction of the Criteria

A coverage measure is the fraction of defined obligations exercised. For branch
coverage, this is executed branch outcomes divided by all outcomes in the stated
scope. The fixed report and the feature-based branch review are kept distinct.

The feature scope follows the selected requirements, not whether a branch was
covered. One method may contain both in-scope and supporting decisions. This
scope definition is clarified during the present review; the detailed
classification in Section 3.3 was not a pre-execution inventory.

Under Chapter 9's definition, an adequacy criterion is satisfied only when every
obligation is satisfied by at least one test and all tests in the evaluated suite
pass (100% pass). A suite can therefore have full execution coverage and still fail this
adequacy criterion. The 100 ms limit is a response acceptance criterion; merely
executing all six workloads does not mean that their responses meet it.

The [structural coverage section](#33-structural-coverage) states the reporting scope,
and the [timing plan](timing-test-plan.md#workload-and-oracle) supplies the
measurement conditions. No numeric partition or boundary coverage percentage
is claimed without a fixed inventory of those obligations.

### 2.3 What the Criteria Can and Cannot Show

The criteria check different weaknesses: branch execution exposes missed case
analysis, boundary cases distinguish rounding rules, and direct byte/state checks
look beyond mock calls. None guarantees that all important cases were identified
or that the oracles are correct. Timing samples also do not establish long-run
reliability. Passing-case counts and execution coverage do not give a count of
distinct faults.

## 3. Results and Evaluations

The [functional run](test-results/2026-12-02-ca-functional-01/RESULTS.md) records:

| Level | Passed / cases | Failures | Errors | Skipped |
| --- | ---: | ---: | ---: | ---: |
| Unit | 65 / 65 | 0 | 0 | 0 |
| Integration | 8 / 8 | 0 | 0 | 0 |
| System | 9 / 10 | 1 | 0 | 0 |
| **Total** | **82 / 83** | **1** | **0** | **0** |

These counts include parameterised rows and retained supporting tests, not 83
distinct requirements. Expected injected exceptions also produce ERROR logs;
these are not additional failed cases.

The separate [timing run](test-results/2026-12-02-ca-timing-01/RESULTS.md) records
six parameterised cases: **5 passed, 1 failed, 0 errors and 0 skipped**. Each
workload has 5 warm-ups and 30 measured responses. Across all six workloads,
30 warm-up and 180 measured samples are retained; all functional checks pass.
[Raw samples and conditions](test-results/2026-12-02-ca-timing-01/timing-results/)
are saved, including the slow registrations.

| Operation | Parcels | Mean ms | p95 ms | Maximum ms | Over 100 ms | Result |
| --- | ---: | ---: | ---: | ---: | ---: | --- |
| Registration POST | 1 | 29.26 | 35.07 | 67.42 | 0 | Passed |
| Registration POST | 10 | 433.86 | 465.27 | 474.52 | 30 | **Failed** |
| Summary GET | 1 | 12.38 | 18.28 | 20.85 | 0 | Passed |
| Summary GET | 10 | 10.74 | 15.70 | 16.06 | 0 | Passed |
| Raw-manifest GET | 1 | 12.25 | 14.17 | 15.37 | 0 | Passed |
| Raw-manifest GET | 10 | 11.91 | 15.18 | 16.04 | 0 | Passed |

### 3.1 Failed Tests

#### R-A6 — Failed Registration Clean-up

##### Analysis and Conclusions

With both the index write and compensating cleanup made to fail, the request
returns 500 and the index count is zero, but one S3 object remains. The passing
unit check shows that cleanup was attempted; direct reads and diagnostic output
show that removal did not succeed. This violates R-A6 despite the correct error
response. The functional suite therefore does not satisfy the combined adequacy
criterion, even where branch execution obligations are covered. The failure is
retained without changing the oracle or repairing the business code.

##### Limitations

This is a controlled simultaneous-failure scenario in LocalStack. It demonstrates
the requirement violation under those conditions, not how often it would happen
in production or what recovery a different deployment might provide.

#### R-Q2 — Response Time

##### Analysis and Conclusions

All 30 measured ten-parcel registrations exceed 100 ms while their functional
checks pass: mean **433.86 ms**, p95 **465.27 ms**, maximum **474.52 ms**.
The workload therefore fails R-Q2, the timing target selected for ST rather than
required by ILP. Registration makes sequential tariff requests, but the timer
cannot separate their cost from other work. The limit and all samples are retained.

##### Limitations

The measurements do not isolate the cause of the delay. They use a local shared
host, controlled tariffs and LocalStack, so they do not establish production
latency. Together with R-A6, this gives two failed test cases, not evidence of two
independently identified implementation defects.

### 3.2 Passed Tests

#### Analysis and Conclusions

The passing Calculation checks match the selected formula, rounding, total/count
and `UNRATED` oracles. Passing Archiving checks preserve the tested manifests,
agree on archive/index links and remove the archive when cleanup is available.
In each of the five passing timing workloads, every measured response is valid
and within 100 ms. These outcomes support the checked requirements for the inputs
and conditions used. Inspection of the [calculation code](../src/main/java/de/campusshop/dispatch/service/ChargeCalculator.java#L16-L20) and [service constructor](../src/main/java/de/campusshop/dispatch/service/ShipmentRegistrationService.java#L46-L54)
separately supports R-Q3's separated responsibilities and replaceable
collaborators; it is not another passed executable test.

#### Limitations

The cases do not establish the correctness of the whole registration use case.
R-A5 still lacks a dedicated real-HTTP missing-resource check. The R-A6 failure
prevents a claim that failed registrations always leave no orphan. Small inputs,
concurrency 1 and local emulation also limit the timing conclusions; these samples
do not establish capacity, cold-start performance or long-run reliability.

### 3.3 Structural Coverage

The [JaCoCo report](test-results/2026-12-02-ca-functional-01/coverage/index.html)
reports only seven production classes: `ChargeCalculator`,
`ShipmentRegistrationService`, `ShipmentQueryService`, `ManifestMapper`,
`RestTariffClient`, `S3ManifestArchive` and `DynamoShipmentRepository`, including
their generated lambda methods. This fixed scope is configured in `pom.xml`.

| Metric | Covered / total | Coverage |
| --- | ---: | ---: |
| Lines | 185 / 217 | 85.25% |
| Branches | 13 / 16 | 81.25% |

#### Analysis and Conclusions

The 16 branch outcomes come from eight decision points. This review maps them to
the selected requirements or the supporting O2/O5 requirements. This is an
explicit feature-based interpretation of the saved report, not a new JaCoCo
filter or a claim that this table existed before measurement.

| Class | Decision and source line | Scope | Covered / outcomes |
| --- | --- | --- | ---: |
| `ShipmentRegistrationService` | Duplicate manifest guard, line 61 | Supporting O2 | 2 / 2 |
| `ShipmentRegistrationService` | Parcel loop continuation/exit, line 79 | Calculation | 2 / 2 |
| `ShipmentRegistrationService` | Null charge contribution, line 85 | Calculation | 2 / 2 |
| `RestTariffClient` | Null tariff response, line 55 | Calculation | 2 / 2 |
| `ManifestMapper` | `UNRATED` mapping, line 37 | Calculation | 2 / 2 |
| `DynamoShipmentRepository` | Missing/present shipment item, line 83 | Archiving retrieval | 2 / 2 |
| `DynamoShipmentRepository` | Existing manifest query, line 111 | Supporting O2 | 1 / 2 |
| `DynamoShipmentRepository` | Carrier-list loop continuation/exit, line 126 | Supporting O5 | 0 / 2 |

Under this classification, **10/10** Calculation and Archiving outcomes and
**3/6** supporting outcomes are executed. The target is **10/10**, not **16/16**,
because the six supporting O2/O5 outcomes are outside the focused functional
scope. All 16 outcomes remain counted, so the combined report stays at
**13/16 (81.25%)**. The three missed outcomes are the existing-manifest result
and both carrier-list loop outcomes. Unexecuted lines also include independent
deletion methods; these remain in the line totals.

The reviewed **10/10** branch execution target is met, but
the functional suite still fails Chapter 9's adequacy criterion because of R-A6.
For example, `ShipmentRegistrationService` has **40/40 lines and 6/6 branches**
covered, yet leaves the wrong storage state in that test. Execution coverage
therefore does not establish correctness.

#### Limitations

The feature classification depends on the selected testing scope. It does not
remove supporting code from the report or show that every useful obligation was
identified. `ChargeCalculator`, `ShipmentQueryService` and `S3ManifestArchive`
have no reported branch counter, so their branch coverage is not applicable.
They still need formula, byte and error-behaviour checks.

JaCoCo does not count exception handling as branches. Executing its counted
outcomes therefore cannot replace explicit cleanup-failure checks, and coverage
does not establish that expected values or assertions are correct.

## Supporting Documents and Evidence

- [LO1 Selected Requirements](LO1-selected-requirements.md)
- [LO2 Test Plan](LO2-test-plan.md)
- [Functional and coverage results](test-results/2026-12-02-ca-functional-01/RESULTS.md)
- [System timing results](test-results/2026-12-02-ca-timing-01/RESULTS.md)
- [Timing test plan](timing-test-plan.md)
- [Service dependencies](../src/main/java/de/campusshop/dispatch/service/ShipmentRegistrationService.java#L46-L54)
