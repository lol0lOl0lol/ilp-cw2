# LO2 test plan

Created: 1 December 2026. Updated: 2 December 2026.
Status: formal C/A execution completed. [Functional/coverage results](test-results/2026-12-02-ca-functional-01/RESULTS.md): 83 cases, one A4 failure. [Separate timing results](test-results/2026-12-02-ca-timing-01/RESULTS.md): six cases, one Q2 failure. Results are detailed in the reports; no business repair was made.

## 1. Priorities and prerequisites

Scope: [C1–C3 and A1–A4](../README.md#requirements-selected-for-focused-testing),
with monetary accuracy/archive fidelity (Q1), response time (Q2), and
maintainability/testability (Q3). Prioritise independent charge/rounding checks,
original-byte preservation and failed-write compensation because incorrect
amounts and lost/orphaned manifests undermine the service's records.
Independent shipment deletion and additional O-area tests are outside the focus;
original supporting tests remain. A4 archive removal is still required.

Use Java 21/Maven 3.9.9. Unit checks require controlled collaborators; integration
requires a controlled tariff HTTP server or the in-memory MVC configuration;
system checks require actual HTTP and a dedicated LocalStack instance. Fixtures
use unique identifiers and clean up their own resources. The retained
[10-test baseline](baseline/2026-12-01-java21/RESULTS.md) describes the original
source; its historical class names and results are not results for this version.

| Plan ID | Requirements | Activity and independent acceptance criterion |
| --- | --- | --- |
| C-T1 | C1/Q1 | Partition and rounding-boundary tests: decimal formula, HALF_UP to two places. For base 1.23, price/kg 0.01, surcharge 0 and weights 0.4/0.5/0.6, expect 1.23/1.24/1.24. |
| C-T2 | C2/Q1 | Check response and indexed totals/counts; two independently rounded 1.24 charges must total 2.48. |
| C-T3 | C3 | Unknown/error/timeout tariffs leave null-valued UNRATED fields, retain/count parcels and do not abort registration; all-unrated total is numerically zero. |
| C-T4 | C1/C3 | Exercise real HTTP client/configuration/mapper with controlled success, error and delayed responses. |
| A-T1 | A1/A3/Q1 | Compare compact, formatted and Unicode/extra-field raw manifests byte-for-byte through storage and HTTP retrieval. |
| A-T2 | A2/A3 | Inspect physical object/item, key/content type and index pointer; check missing archive behaviour. |
| A-T3 | A4 | Failed index write must return 500 and leave neither an index nor an orphaned archive; include failed compensation and retain a genuine failing assertion. |
| Q-T1 | Q2 | [Timing plan](Q2-timing-plan.md): POST, summary GET and raw-manifest GET, 1/10 parcels, five warm-ups and 30 measured requests per workload; each measured response must be valid and <=100 ms. |
| Q-T2 | Q3 | [Source inspection](Q3-inspection.md): review responsibility/dependency boundaries and test seams, including the open A4 finding; corroborate replaceability through isolated checks. |

[Structural coverage](structural-coverage-plan.md) records line/branch counts over
seven fixed production classes, then reviews missed C/A outcomes. Out-of-focus
methods stay visible in class totals; do not add unrelated tests to inflate them.

## 2. Instrumentation and scaffolding

| Observation | Visibility/instrumentation | Scaffolding and limitation |
| --- | --- | --- |
| Amounts, fields and bytes | Existing return values/API responses plus assertions against independent amounts and original bytes | JUnit fixtures and Mockito; mocked calls alone do not prove persistence. |
| Archive/index effects | Captured arguments, direct SDK reads, correlated object keys and residual-state output | Controlled failures and unique LocalStack resources; emulation does not establish production AWS behaviour. |
| HTTP elapsed time | Added nanoTime measurements and complete CSV/summary output | Fixed sequential workload; probes, shared host resources and dependency settings affect time. |
| Executed code | Optional JaCoCo runtime probes and HTML/XML/CSV reports | Coverage runs separately from timing; exception paths still need explicit tests. |

Reuse existing observable interfaces where sufficient; no business-source logging
is added. Test helpers control/observe behaviour without repairing the application.
Keep functional failures, unexpected test errors and skipped execution distinct.

## 3. Lifecycle placement, risks and review

Adapt Chapter 20's iterative XP testing sequence to testing existing software:
select/refine requirements and expected results, implement isolated checks,
connect components incrementally, exercise system requirements, then review and
refine the next iteration. This is not a claim that the original ILP development
used TDD, pair programming or a full XP process.

Test files mirror the levels: `unit/`, `integration/`, and `system/` under
`src/test/java/de/campusshop/dispatch/`. Integration support is scaffolding,
not another test level. Run selected classes sequentially, preserve environment
and source identity, collect coverage with functional checks, and measure timing
without coverage. Failed requirements remain reported; no business repair is
planned. Timing may still be measured after recording a functional shortfall,
without treating that measurement as proof of overall acceptance.

Main risks: missing prerequisites can block execution; mocks can hide interaction
faults; compensating removal can itself fail; reused assumptions can corrupt
oracles; scheduling/GC can vary timing. Use isolated environments, independent
expected values, actual storage inspection and complete samples. Record blocked
or deferred work and its effect on conclusions. Same source alone does not ensure
identical outcomes.

Review plan omissions, oracle quality and observability after each group. Preserve
baseline history, report genuine A4 failure, and update status from implemented to
executed/passed/failed only using saved evidence. The reduced scope removes
independent deletion; it does not remove compensating cleanup from A4.

Course basis: LO2 Tutorial pp4,6–9 (three planning sections) and Chapter 20
pp11–12 (iterative example). Detailed execution results and inspection evidence
are linked separately so the plan remains concise.
