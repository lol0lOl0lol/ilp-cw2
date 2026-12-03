# LO3 Testing Results and Evaluations

This document records how the [LO2 Test Plan](LO2-test-plan.md) was applied to
Shipment Charge Calculation and Raw Manifest Archiving and Retrieval. Results
refer to the saved executions on 2 December 2026.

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
returned fields and captured repository arguments. Tariff/storage collaborators
are mocked. At integration level,
[`TariffHttpIntegrationTest`](../src/test/java/de/campusshop/dispatch/integration/TariffHttpIntegrationTest.java)
connects the real client, configuration and mapper to a controlled HTTP stub;
paths and mapped values are checked, with 404, 503 and delayed responses exercising
unavailable-tariff outcomes. System checks follow these values through POST
responses and the LocalStack index.

### 1.2 Raw Manifest Archiving and Retrieval

Unit tests capture SDK arguments and check ordering, retrieval exceptions and
cleanup calls. [`ShipmentApiIntegrationTest`](../src/test/java/de/campusshop/dispatch/integration/ShipmentApiIntegrationTest.java)
connects MVC handling, services and in-memory storage through MockMvc; this does
not use an external application HTTP socket.

[`ManifestWorkflowSystemTest`](../src/test/java/de/campusshop/dispatch/system/ManifestWorkflowSystemTest.java)
uses real HTTP and LocalStack. Compact, formatted and Unicode manifests are
compared byte-for-byte after storage and retrieval, including unknown fields.
Direct SDK reads check object keys, content type and corresponding index entries.
Injected archive/index/cleanup failures check error responses and residual state.

The planned component and HTTP approaches were implemented, but R-A3 still lacks
a dedicated real-HTTP missing-resource 404 case. Query unit tests cover the
corresponding exceptions; that does not establish the HTTP outcome.

### 1.3 Timing, Structural Testing and Inspection

[`ShipmentResponseTimeTest`](../src/test/java/de/campusshop/dispatch/system/ShipmentResponseTimeTest.java)
measures POST, summary GET and raw-manifest GET for 1 and 10 parcels. Each workload
has 5 warm-ups and 30 measurements; functional assertions are outside the timer.
The run excludes JaCoCo to avoid probe overhead.

JaCoCo records line and branch execution for the fixed seven-class scope.
Failure-injection tests also check exception paths, which its branch counter does
not measure. The [source inspection](Q3-inspection.md) assesses R-Q3's separated
responsibilities and replaceable dependencies. This is an AI-assisted individual
inspection, not an independent peer review.

## 2. Evaluation Criteria for Testing Adequacy

| Technique | Criterion and reason |
| --- | --- |
| Partitioning and boundary tests | Selected cases must match independent amounts, two-decimal output, final half-up rounding and rounded-parcel totals. Boundary cases distinguish rounding rules that ordinary values may not separate. |
| Archive and interaction checks | Original bytes, mapped values and linked archive/index data must agree. Failure cases need the required response and stored state; verifying a mock call alone cannot establish persistence or cleanup. |
| Structural testing | Review both outcomes of every reachable conditional relevant to Calculations and Archiving, using covered/total counts over the fixed seven classes. Review missed outcomes rather than impose an arbitrary percentage gate. Classes with no reported branches have branch coverage not applicable. |
| Timing tests | All 30 measured responses per workload must be functionally valid and each take at most 100 ms under the stated conditions. Means and percentiles describe the samples but do not replace this per-response criterion. |
| Source inspection | Assess separated responsibilities and replaceable dependencies against R-Q3, citing source evidence and limitations. This is a qualitative judgement, not a numerical maintainability score. |

The [structural criteria](structural-coverage-plan.md#adequacy-and-interpretation)
and [timing plan](Q2-timing-plan.md#workload-and-oracle) define scope and sampling.
Passing selected cases does not establish exhaustive input coverage or long-run
reliability. Test-case counts and execution coverage also do not measure the
number of distinct faults found.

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

#### R-A4 — Failed Registration Clean-up

The [functional run](test-results/2026-12-02-ca-functional-01/RESULTS.md) exposes an
R-A4 failure. When both the index write and compensating cleanup fail, the request
returns 500 and the index count is zero, but an archived S3 object remains.

R-A4 requires no orphaned archive after the failed registration. The remaining
object therefore represents an unmet requirement, even though the response reports
an error correctly. The passing unit check of cleanup attempts and exception
preservation cannot exclude this outcome; diagnostic output and direct storage
reads identified the orphan. The failure is retained without changing the oracle
or repairing the business code.

#### R-Q2 — Response Time

The [timing run](test-results/2026-12-02-ca-timing-01/RESULTS.md) fails the selected
100 ms target for ten-parcel registration. All 30 measured requests in this workload
exceed the limit, while their functional checks pass: mean **433.86 ms**, p95
**465.27 ms**, maximum **474.52 ms**.

These observations do not meet R-Q2 under the stated conditions. This target was
selected for ST, not required by ILP. The measurements establish the shortfall,
but do not isolate its cause. Registration makes sequential tariff requests;
that alone does not show which layer causes the delay. The limit and all samples
are retained rather than adjusted to make the test pass.

These are two failed test cases, not evidence of two independently identified
implementation defects: one violates R-A4, while the other misses a selected local
performance target.

### 3.2 Passed Tests

Passing C checks match the selected formula, rounding, total/count and `UNRATED`
oracles. Passing A checks preserve the tested raw manifests, agree on archive/index
links and remove the archive when compensating cleanup is available. They support
these particular outcomes; the R-A4 failure prevents a claim that failed
registrations always leave no orphan.

The five passing timing workloads meet the per-response criterion for their
measured samples. The client/server share local resources, with controlled
tariffs, LocalStack and concurrency 1. Passing these samples does not establish
cold-start performance, capacity, production AWS behaviour or long-run reliability.

The [inspection](Q3-inspection.md#assessment-and-limits) also supports separated
responsibilities and replaceable collaborators, with fixture/wiring costs and
shared-review assumptions noted. This qualitative finding is not an additional
passed executable test.

### 3.3 Structural Coverage

The [JaCoCo report](test-results/2026-12-02-ca-functional-01/coverage/index.html)
uses the [fixed seven-class scope](structural-coverage-plan.md#fixed-reporting-scope):

| Metric | Covered / total | Coverage |
| --- | ---: | ---: |
| Lines | 185 / 217 | 85.25% |
| Branches | 13 / 16 | 81.25% |

The three missed branch outcomes are in `DynamoShipmentRepository`: the
duplicate-existing outcome at line 111 and carrier-list iteration at line 126.
These concern supporting O2/O5 behaviours, outside the focused Calculations and Archiving assessment.
Unexecuted lines also include independent shipment deletion. The denominator is
retained rather than narrowed to improve the percentages.

`ShipmentRegistrationService` has **40/40 lines and 6/6 branches** covered, yet
R-A4 fails. Executing all its reported control-flow elements therefore did not
establish correctness. JaCoCo does not count exception handling as branches, so
the explicit failure checks remain necessary even when branch coverage is full.

## Supporting Documents and Evidence

- [LO1 Selected Requirements](LO1-selected-requirements.md)
- [LO2 Test Plan](LO2-test-plan.md)
- [Functional and coverage results](test-results/2026-12-02-ca-functional-01/RESULTS.md)
- [System timing results](test-results/2026-12-02-ca-timing-01/RESULTS.md)
- [Structural coverage scope and criteria](structural-coverage-plan.md)
- [Timing test plan](Q2-timing-plan.md)
- [Maintainability and testability inspection](Q3-inspection.md)
