# LO2 test plan

Created: 1 December 2026. Updated: 2 December 2026. Status: functional/timing source and coverage collection implemented; formal selected-test reruns and structural gap review pending. Non-baseline trial records were cleared. Q3 source inspection is recorded separately.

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

Following the user's scope clarification, further additions must concern C, A or
D (or the already selected quality attributes). Original baseline O-area tests
are retained. On 2 December, the additional standalone carrier-list unit tests
and repository duplicate-query tests were removed to keep the selected scope.
Summary retrieval checks remain as support for charge visibility and deletion;
D1 still checks that deleted shipments disappear from carrier listings. No new
O tests were added during the integration phase.

On 2 December the user chose to retain business implementation issues for
portfolio analysis, remove all non-baseline trial records, and rerun the tests
individually before citing final results. Test oracles must follow requirements:
A4 asserts no residual archive after a failed registration, including compensation
failure. A residual object must produce a real test failure, not a green
characterisation result. D3 checks the required failure response; residual state
is recorded as an observation because atomic rollback is not specified.
Test/scaffolding defects must still be corrected. No business repair is planned.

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
- At baseline, the existing automated suite did not exercise the real HTTP tariff
  client or S3/DynamoDB adapters; the additional test source now targets them.
- The baseline used Eclipse Temurin OpenJDK 21.0.7 and Maven 3.9.9 in an isolated
  Docker container. The directly checked host JDK is Microsoft OpenJDK 25.0.4.1;
  it was not used for this baseline. Image identity and environment are recorded
  with the reports.
- The Maven Wrapper specifies Maven 3.9.9. Structural coverage collection is now
  configured in the ST `coverage` profile; numerical results remain unmeasured.
- The user reports completing the LO2 quiz. Its pass status and score have not
  been recorded here.

### Planned checks

Only B0 has a retained execution report. Additional test source is implemented,
but this revised test set has not been formally rerun. Earlier trial reports and
all references to their pass totals have been removed at the user's request.
No previous green total should be presented as the result of the revised tests.

Tests use JUnit @Nested and display names to group requirements. Q attributes
are cross-cutting; the combined API workflow retains its C/A/D scope. The total
number of cases is an outcome of test discovery and parameter rows, not a target
or configured limit.

Future runs should select one class, requirement group or method explicitly,
record source hashes and environment, and retain genuine failures. Source equality
alone does not guarantee identical results: timing, scheduling, external service
behaviour and shared state can affect execution.

| Plan ID | Requirements | Priority and approach | Preconditions and independent expected result |
| --- | --- | --- | --- |
| B0 | Existing suite | Completed: baseline established | Java 21 / Maven 3.9.9; 10 passed, 0 failures/errors/skipped. See the linked baseline report for source identity, environment and raw results. |
| C-T1 | C1, Q1 | Implemented; formal rerun pending | Formula, decimal scale, rounding boundaries and rounding order using independent expected amounts. |
| C-T2 | C2, Q1 | Implemented; formal rerun pending | Check per-parcel rounding, response totals/counts and repository write arguments. |
| C-T3 | C2–C3 | Implemented; formal rerun pending | Mixed and all-unrated shipments, null fields, counts and totals. |
| C-T4 | C1, C3 | Implemented; formal rerun pending | Real client/configuration/mapper with actual controlled HTTP responses and a delayed response. |
| A-T1 | A1, A3, Q1 | Implemented; formal rerun pending | Compact, pretty and Unicode/extra-field manifests compared byte-for-byte through S3 and HTTP. |
| A-T2 | A2–A3 | Implemented; formal rerun pending | Check physical object/item, object key/content type and index pointer. |
| A-T3 | A4 | Implemented; formal rerun pending | Both normal compensation and failed compensation must leave no orphan under the stated A4 requirement. A failing assertion is retained for analysis; no expected-failure suppression is used. |
| D-T1 | D1–D2 | Implemented; formal rerun pending | Successful deletion clears both stores; retrieval/listing and unrelated data are checked. |
| D-T2 | D3 | Implemented; formal rerun pending | Assert 500/INTERNAL_ERROR for controlled deletion failures; record store state and retrieval responses without adding an atomic-rollback requirement. |
| Q-T1 | Q2 | Implemented; formal run pending | [Timing plan](Q2-timing-plan.md): four C/A/D HTTP operations, 1/10 parcels, 5 warm-ups and 30 measured responses per workload; each measured response must be valid and <= 100 ms. |
| Q-T2 | Q3 | Inspection recorded; execution corroboration pending | [Inspection](Q3-inspection.md) records dependency/responsibility boundaries, I4/I5 issues and limitations; isolated test reruns will corroborate replaceability. |

For C-T1, a candidate fixture is `baseFee = 1.23`, `pricePerKg = 0.01`, and
`fuelSurchargeRate = 0`, with weights `0.4`, `0.5` and `0.6`. The unrounded charges
are `1.234`, `1.235` and `1.236`; expected rounded charges are `1.23`, `1.24` and
`1.24`. Two parcels at weight `0.5` should total `2.48`, exercising C-T2.
These expectations are derived from the specification, not from the calculator.

For structural testing, identify relevant branches in the selected calculation,
registration, query, mapping and adapter logic. Map tests to those branches and
record uncovered cases. The [structural plan](structural-coverage-plan.md) fixes
seven reporting classes and a relevant-branch review target before measurement;
coverage does not establish absence of faults. Coverage and timing use separate
run modes. Test failures remain failures even when a coverage report is generated.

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
