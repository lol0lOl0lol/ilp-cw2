# LO3 Testing Results and Evaluations

## 1. Applied Testing Techniques

### 1.1 Shipment Charge Calculation

[`ChargeCalculatorTest`](../src/test/java/de/campusshop/dispatch/unit/service/ChargeCalculatorTest.java)
uses equivalence partitioning to select representative combinations of `baseFee`,
`pricePerKg`, `fuelSurchargeRate` and `weightKg`, including zero and non-zero
weight-based fees and surcharges. I calculate the expected amounts independently
and write them directly in the tests.

Boundary value tests check below, at and above half-cent thresholds: for example,
`4.504`, `4.505` and `4.506` should produce `4.50`, `4.51` and `4.51`.
`4.995 → 5.00` checks a carry. Other cases check fractional weights, two-decimal
output and rounding after the whole formula: `1.3574 → 1.36`, where premature
rounding would produce `1.35`.

[`ShipmentRegistrationServiceTest`](../src/test/java/de/campusshop/dispatch/unit/service/ShipmentRegistrationServiceTest.java)
checks totals of individually rounded charges, mixed and all-`UNRATED` shipments,
counts, returned fields and repository arguments. It uses the real calculator
(R-C5), with tariff and storage collaborators mocked. At integration level,
[`TariffHttpIntegrationTest`](../src/test/java/de/campusshop/dispatch/integration/TariffHttpIntegrationTest.java)
connects the real client, configuration and mapper to a controlled HTTP stub;
paths and mapped values are checked, with 404, 503 and delayed responses exercising
unavailable-tariff outcomes (R-C4). System checks follow these values through POST
responses and the LocalStack index.

### 1.2 Raw Manifest Archiving and Retrieval

Unit tests capture SDK arguments and check ordering, retrieval exceptions and
clean-up calls. [`ShipmentApiIntegrationTest`](../src/test/java/de/campusshop/dispatch/integration/ShipmentApiIntegrationTest.java)
connects MVC handling, services and in-memory storage through MockMvc, in-process.
The write and retrieval interactions check R-A3/R-A4.

[`ManifestWorkflowSystemTest`](../src/test/java/de/campusshop/dispatch/system/ManifestWorkflowSystemTest.java)
uses real HTTP and LocalStack. Compact, formatted and Unicode manifests are
compared byte-for-byte after storage and retrieval, including unknown fields.
Direct SDK reads check object keys, content type and corresponding index entries.
Injected failures in archiving, index writing and clean-up check error responses
and any remaining stored data.

### 1.3 Timing, Structural Testing and Inspection

[`ShipmentResponseTimeTest`](../src/test/java/de/campusshop/dispatch/system/ShipmentResponseTimeTest.java)
measures POST, summary GET and raw-manifest GET for 1 and 10 parcels. Each workload
has 5 warm-ups and 30 measurements; functional assertions are outside the timer.
The run excludes JaCoCo to avoid probe overhead.

JaCoCo records line and branch execution for seven classes. Failure-injection
tests check exception paths separately. Inspection of the
[calculation code](../src/main/java/de/campusshop/dispatch/service/ChargeCalculator.java#L16-L20)
and [service constructor](../src/main/java/de/campusshop/dispatch/service/ShipmentRegistrationService.java#L46-L54)
assesses R-Q3's separated responsibilities and replaceable dependencies.
This is an AI-assisted individual inspection, not an independent peer review.

## 2. Evaluation Criteria for Testing Adequacy

Following Chapter 9, I use test obligations to describe what a thorough test set
should exercise.

### 2.1 Test Obligations and Their Sources

- **Calculation requirements**

  Check selected fee and surcharge combinations, rounding boundaries, totals of
  rounded parcel charges, and rated, mixed and all-unrated shipments against
  independent expected amounts and required fields.

  AssertJ checks amounts, scale and fields; parameter capture checks repository arguments.

  <br>

- **Archiving and interaction requirements**

  Check original-byte preservation, matching archives and index entries, retrieval,
  and selected write and clean-up failures through responses and stored state.

  Controlled collaborators provide scaffolding; captured SDK arguments and
  direct storage reads let me check the effects with AssertJ.

  <br>

- **Production code**

  Execute all ten identified Calculation and Archiving branch outcomes at least
  once: target **10/10**.

  JaCoCo measures executed outcomes; Section 3.3 lists the decisions and scope.

  <br>

- **Response-time requirement**

  Check POST, summary GET and raw-manifest GET with 1 and 10 parcels. After five
  warm-ups, all 30 measured responses per workload must be valid and take at most 100 ms.

  `System.nanoTime()` measures elapsed time, saved in CSV and JSON files.
  Functional assertions check validity outside the timer.

  <br>

- **Qualitative requirement R-Q3**

  Inspect separated responsibilities and replaceable dependencies.

  Source inspection uses the [calculation code](../src/main/java/de/campusshop/dispatch/service/ChargeCalculator.java#L16-L20) and [service constructor](../src/main/java/de/campusshop/dispatch/service/ShipmentRegistrationService.java#L46-L54);
  this is a qualitative assessment.

### 2.2 Coverage and Satisfaction of the Criteria

A coverage measure is the fraction of defined obligations exercised. Branch
coverage divides executed branch outcomes by all outcomes in the stated scope.
I report the full JaCoCo results separately from the ten outcomes relevant to
the selected requirements.

Under Chapter 9's definition, an adequacy criterion is satisfied only when every
obligation is satisfied by at least one test and all tests in the evaluated suite
pass (100% pass). Full execution coverage alone is therefore insufficient.
The 100 ms limit is a performance criterion, not a coverage measure.

The [timing plan](timing-test-plan.md#workload-and-oracle) defines the measurement
conditions. I do not report a partition or boundary coverage percentage without
a fixed inventory of those obligations.

### 2.3 What the Criteria Can and Cannot Show

Branch coverage shows unexecuted decisions, boundary cases distinguish rounding
rules, and direct byte and state checks go beyond mock calls. But the obligations
may miss important cases, and expected values or assertions may be wrong.
Passing-case counts and coverage do not count distinct faults.

## 3. Results and Evaluations

The [functional run](test-results/2026-12-02-ca-functional-01/RESULTS.md) on 2 December 2026 records:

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
six parameterised cases: **5 passed, 1 failed, 0 errors and 0 skipped**.
The [raw samples and conditions](test-results/2026-12-02-ca-timing-01/timing-results/)
contain 30 warm-up and 180 measured samples; all functional checks pass.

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

With both the index write and compensating clean-up made to fail, the request
returns 500 and the index count is zero, but one S3 object remains. The passing
unit check shows that clean-up was attempted; direct reads and diagnostic output
show that removal did not succeed. This violates R-A6 despite the correct error
response.

##### Limitations

This controlled LocalStack scenario demonstrates the violation under injected
failures, not how often it would happen in production or what recovery another
deployment might provide.

#### R-Q2 — Response Time

##### Analysis and Conclusions

All 30 measured ten-parcel registrations exceed 100 ms while their functional
checks pass. This fails R-Q2, the timing target selected for ST rather than
required by ILP. Registration makes sequential tariff requests, but the timer
cannot separate their cost from other work.

##### Limitations

The measurements use a local shared host, controlled tariffs and LocalStack, so they do not establish production
latency. Together with R-A6, this gives two failed test cases, not evidence of two
independently identified implementation defects.

### 3.2 Passed Tests

#### Analysis and Conclusions

The passing Calculation tests produce the expected charges, rounding, totals,
counts and `UNRATED` fields. Passing Archiving tests preserve the tested manifests,
match archives to index entries and remove the archive when clean-up is available.
All measured responses in the five passing timing workloads are valid and within
100 ms. These results support the checked requirements under the tested conditions.
The source inspection also supports R-Q3; it is not a passed executable test.

#### Limitations

The cases do not establish the correctness of the whole registration use case.
R-A5 has unit exception checks but lacks a dedicated real-HTTP missing-resource
404 check. Small inputs and concurrency 1 do not establish capacity, cold-start
performance or long-run reliability.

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

The 16 branch outcomes come from eight decision points. I classify the saved
outcomes by the selected requirements or supporting O2/O5 requirements. This
classification is retrospective, not a new JaCoCo filter. Scope follows the
requirements rather than whether an outcome was covered; one method can contain both
in-scope and supporting decisions.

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

The **10/10** branch execution target is met, but
the functional suite still fails Chapter 9's adequacy criterion because of R-A6.
For example, `ShipmentRegistrationService` has **40/40 lines and 6/6 branches**
covered, yet leaves the wrong storage state in that test. Execution coverage
therefore does not establish correctness.

#### Limitations

The manual classification may omit useful obligations. `ChargeCalculator`, `ShipmentQueryService` and `S3ManifestArchive`
have no reported branch counter, so their branch coverage is not applicable.
They still need formula, byte and error-behaviour checks.

JaCoCo does not count exception handling as branches. Executing its counted
outcomes therefore cannot replace explicit clean-up-failure checks.

## Supporting Documents and Evidence

- [LO1 Selected Requirements](LO1-selected-requirements.md)
- [LO2 Test Plan](LO2-test-plan.md)
- [Functional and coverage results](test-results/2026-12-02-ca-functional-01/RESULTS.md)
- [System timing results](test-results/2026-12-02-ca-timing-01/RESULTS.md)
- [Timing test plan](timing-test-plan.md)
- [Service dependencies](../src/main/java/de/campusshop/dispatch/service/ShipmentRegistrationService.java#L46-L54)
