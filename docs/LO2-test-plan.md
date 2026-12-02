# LO2 test plan

Created: 1 December 2026. Updated: 2 December 2026. Status: C-T1 and C-T2 implemented and passed; remaining ST groups planned.

This plan applies to the Software Testing working copy of the completed ILP CW2
project. Requirement IDs refer to the [README catalogue](../README.md#requirements).
It provides supporting evidence for LO2; it is not an execution report.

The course basis is the LO2 Tutorial, PDF pages 4 and 6–9: priorities and
prerequisites; instrumentation and scaffolding; lifecycle placement and risk.
The planning process below draws on Chapter 20, PDF pages 11–12.

## 1. Priorities and prerequisites

The selected scope is charge calculation, raw-manifest archiving and shipment
deletion, together with Q1–Q3. Other requirements may support these workflows but
are not separate areas for focused evaluation.

Prioritise monetary and evidence integrity, then failure handling and component
interactions. Incorrect charges affect financial records; changed or orphaned
manifests compromise the evidence; incomplete deletion can leave inconsistent
archive and index state. Timing and qualitative checks remain part of the plan.

### Starting point

- The [Java 21 baseline](baseline/2026-12-01-java21/RESULTS.md), executed on
  1 December 2026, passed all 10 existing tests in three classes, with no failures,
  errors or skipped tests. Source/build hashes were unchanged after execution.
- Existing tests cover simulated tariffs, registration with mocked dependencies,
  and an in-process API workflow with in-memory stores.
- The existing automated suite does not exercise the real HTTP tariff client or
  S3/DynamoDB adapters.
- The baseline used Eclipse Temurin OpenJDK 21.0.7 and Maven 3.9.9 in an isolated
  Docker container. The directly checked host JDK is Microsoft OpenJDK 25.0.4.1;
  it was not used for this baseline. Image identity and environment are recorded
  with the reports.
- The Maven Wrapper specifies Maven 3.9.9. Structural coverage collection is not
  yet configured.
- The user reports completing the LO2 quiz. Its pass status and score have not
  been recorded here.

### Planned checks

B0, C-T1 and C-T2 are **executed and passed**. The other ST groups remain **planned**. The IDs
identify groups of checks, not a promised count of test methods. Final test names
and execution reports will be linked after implementation.

Implemented tests are organised by requirement groups using JUnit `@Nested`
where a class spans multiple areas, and `@DisplayName` for requirement labels.
Q attributes remain cross-cutting, and the combined API workflow retains its
C/A/D scope. The [post-grouping run](test-results/2026-12-02-requirement-groups/RESULTS.md)
passed the same 34 cases; historical report paths are retained.

| Plan ID | Requirements | Priority and approach | Preconditions and independent expected result |
| --- | --- | --- | --- |
| B0 | Existing suite | Completed: baseline established | Java 21 / Maven 3.9.9; 10 passed, 0 failures/errors/skipped. See the linked baseline report for source identity, environment and raw results. |
| C-T1 | C1, Q1 | High: implemented and passed | 20 executed cases in `ChargeCalculatorTest` check the formula, HALF_UP boundaries, zero surcharge, decimal scale and rounding order. See the linked execution evidence below. |
| C-T2 | C2, Q1 | High: implemented and passed | Four parameterised service cases distinguish per-parcel rounding from final-sum rounding and check response totals/counts and repository write arguments. See execution evidence below. |
| C-T3 | C2–C3 | High: rated/unrated partitions | Control `TariffClient` results; check mixed and all-unrated shipments, parcel counts, null fields and totals. |
| C-T4 | C1, C3 | High: component integration | Real `RestTariffClient` and mapper with a controlled HTTP service; check 200, 404, 5xx and timeout behaviour without calling a real external tariff provider. |
| A-T1 | A1, A3, Q1 | High: functional and API tests | Preserve original UTF-8 input with whitespace and extra fields; compare retrieved bytes directly with that input. |
| A-T2 | A2–A3 | High: storage integration | Real storage repositories and AWS SDK clients connected to LocalStack, with controlled tariffs; check object key, content type, bytes and the corresponding shipment index. |
| A-T3 | A4 | High: failed-write and compensation paths | Make the index write fail after archiving; check the error and clean-up. Call verification supports the isolated service test; a storage check is needed to establish physical removal. Also investigate failure of the clean-up itself. |
| D-T1 | D1–D2 | High: unit and API workflow tests | Seed a shipment and an unrelated shipment; check successful deletion, unknown/repeated deletion, archive and index absence, and preservation of unrelated data. |
| D-T2 | D3 | High: failure paths and branch testing | Fail archive removal and index removal separately; check reported failure, subsequent calls and residual state. Do not assume that a 500 response implies rollback. |
| Q-T1 | Q2 | After the functional baseline: timing tests | Fix the local HTTP workload, input sizes, load, warm-up, tariff/storage modes and timing boundaries before execution; retain raw samples and report compliance with the 100 ms requirement. |
| Q-T2 | Q3 | Throughout: inspection and isolated tests | Review responsibility and dependency boundaries, record findings, and demonstrate replacement of tariff/storage dependencies. |

For C-T1, a candidate fixture is `baseFee = 1.23`, `pricePerKg = 0.01`, and
`fuelSurchargeRate = 0`, with weights `0.4`, `0.5` and `0.6`. The unrounded charges
are `1.234`, `1.235` and `1.236`; expected rounded charges are `1.23`, `1.24` and
`1.24`. Two parcels at weight `0.5` should total `2.48`, exercising C-T2.
These expectations are derived from the specification, not from the calculator.

C-T1 [execution evidence](test-results/2026-12-02-charge-calculator-complete/RESULTS.md):
20 calculator cases passed, alongside all 10 existing tests. The suite checks
numeric results and two-decimal scale using positive weights. Earlier failed
assertions and their test-design corrections are retained in the review reports.

C-T2 [execution evidence](test-results/2026-12-02-shipment-totals/RESULTS.md):
four new aggregation cases passed, and the full suite passed 34 cases. Totals and
counts were checked in the response and captured repository write; real DynamoDB
persistence remains a separate integration check.

For structural testing, identify relevant branches in the selected calculation,
registration, query, mapping and adapter logic. Map tests to those branches and
record uncovered cases. Coverage scope and numerical targets must be justified
before interpreting results; coverage does not establish absence of faults.

## 2. Instrumentation and scaffolding

Record whether each mechanism already exists or is added during ST work. A tool
name alone is not evidence of instrumentation.

| Observation needed | Instrumentation or existing visibility | Scaffolding and oracle | Limitation to evaluate |
| --- | --- | --- | --- |
| Charges, totals and unrated fields | Existing return values and response DTOs; assertions recording expected/actual values | JUnit fixtures, controlled tariff results and independently calculated amounts | Response values alone do not establish correct persistence. |
| Original manifest bytes | Existing archive retrieval/API response; byte comparison | Preserve the original byte array, unique manifest IDs and isolated storage data | Parsed JSON equality is insufficient; in-memory stores do not exercise S3. |
| Storage effects and operation order | Repository reads, captured keys and mock interaction records; add an operation trace only if needed | Mockito failures or controlled wrappers, LocalStack fixtures and clean-up | Observing a method call does not prove the external effect completed. |
| HTTP response time | Add elapsed-time measurement around the defined real HTTP request boundary and retain raw samples | Fixed workload, warm-up, controlled dependencies and environment record | Client/probe overhead and dependency configuration affect the measured result. |
| Executed branches | Add coverage collection to the ST build and save the report, subject to runtime compatibility | Run the relevant tests under the coverage agent | Instrumentation overhead can distort performance; collect timing separately. |

Prefer existing observable outputs and read interfaces when sufficient. If a blind
spot requires a new observation mechanism, record its location, purpose, effect
on normal behaviour, overhead and remaining limitations. Do not add production
logging solely to claim that instrumentation exists.

Fixtures must use unique identifiers and clean up their own test data. Separate
in-memory, mocked HTTP and LocalStack configurations in reports.

## 3. Lifecycle placement, risks and review

Use an incremental adaptation of the XP testing sequence shown in Chapter 20:
select and refine a requirement, define expected results and unit/acceptance
checks, implement a small test group, execute it, then review findings and refine
the next iteration. This describes the ST extension process for existing software,
not the original ILP development history.

| Stage | Work and prerequisite | Reviewable output |
| --- | --- | --- |
| Preparation | Inspect requirements and current tests; establish B0; fix independent expectations | Baseline report, environment record and this initial plan |
| Isolated component checks | C-T1–C-T3 and the isolated A-T3/D-T1/D-T2 cases; dependencies can be controlled without Docker | New test source, reports and an initial requirement-to-test mapping |
| Incremental integration | C-T4, A-T1–A-T3 and D-T1/D-T2 with explicitly listed real and substituted components | HTTP/storage interaction evidence and residual-state observations |
| System and quality checks | Q-T1 after a stable functional workflow; Q-T2 and coverage analysis alongside test development | Timing samples, inspection findings, coverage and instrumentation evaluation |
| Review and feedback | Compare the planned checks with actual results and uncovered requirements | Plan changes, reasons, remaining risks and material for LO2–LO4 |

### Risks and responses

- **Java/tool compatibility:** verify the runtime before using reports; record a
  different runtime explicitly rather than treating it as Java 21 execution.
- **Container or dependency problems:** prepare fixtures and isolated checks while
  diagnosing the environment; label unexecuted integration checks honestly.
- **Partial storage failure:** inspect both stores and compensation failure;
  retain failures as evidence instead of changing expected results to fit code.
- **Shared implementation assumptions:** derive expected amounts and bytes
  independently and inspect the tests as well as the application.
- **Timing variability:** define the workload first, retain all samples and state
  the environment to which conclusions apply.
- **Limited time:** complete the high-priority functional and failure-path groups
  first; record any deferred checks and their impact on conclusions.

Update the status of each group through planned, implemented, executed and
passed/failed as evidence becomes available. Record skipped or blocked execution
separately. Keep reports tied to the tested source version and environment.

For LO2 evaluation, review missing scenarios, dependency assumptions and oracle
quality. Evaluate whether the observations are sufficient, reproducible and
correlatable to an operation, and whether instrumentation changes behaviour or
timing. Record a small set of justified improvements rather than claiming that
the plan or instrumentation is complete.
