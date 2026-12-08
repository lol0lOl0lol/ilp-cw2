# LO5 Reviews and Automated Testing

## 1. Code Review

Review dates: 7–8 December 2026.
Reviewed source: commit `86600d4f69e3c56e8a179ff3bd9e3a2d4ebf2d50`.
Method: AI-assisted individual static review. This is not an independent peer review.

### 1.1 Review Criteria

I use the five questions in the course's **Checklist for Review** (*Test
Automation*, page 22) as the headings below. The review covers the selected
Calculation and Archiving code, including tariff mapping, registration,
storage, retrieval and HTTP exception handling. Each checkbox records a
source-based observation within this scope, with existing tests as supporting evidence.

#### Meaningful Naming

- [x] Do class and method names make their main roles understandable?

  `ChargeCalculator.charge`, `S3ManifestArchive.archive` and
  `ShipmentQueryService.manifest` make the calculation, storage and retrieval
  roles clear.

- [x] Do data names communicate their content or units?

  Names such as `weightKg`, `totalCharge` and `manifestKey` distinguish the
  values being passed.

#### Data Errors

- [x] Are unavailable tariffs handled consistently in the selected calculation paths?

  `RestTariffClient.findTariff` returns an empty result for HTTP failures or a
  missing response. Registration and `ManifestMapper` preserve the parcel as
  `UNRATED`, with no charge, while keeping its identifier and weight.

- [x] Are missing index entries and archived manifests handled explicitly?

  `ShipmentQueryService.manifest` checks both optional results and throws
  `ShipmentNotFoundException` when either is absent. `ProblemReportAdvice`
  maps that exception to 404.

#### Exception Handling

- [x] Are the original write failure and a subsequent clean-up failure both preserved?

  The [registration catch block](https://github.com/lol0lOl0lol/ilp-cw2/blob/86600d4f69e3c56e8a179ff3bd9e3a2d4ebf2d50/src/main/java/de/campusshop/dispatch/service/ShipmentRegistrationService.java#L108-L115)
  attempts clean-up, attaches a clean-up exception using `addSuppressed`, and
  rethrows the original index-write exception.

- [x] Is there an explicit HTTP handler for unexpected exceptions?

  The [exception handler](https://github.com/lol0lOl0lol/ilp-cw2/blob/86600d4f69e3c56e8a179ff3bd9e3a2d4ebf2d50/src/main/java/de/campusshop/dispatch/controller/ProblemReportAdvice.java#L75-L78)
  logs the exception chain and returns one generic HTTP 500 response.

- [ ] Is further recovery provided when the clean-up operation also fails?

#### Type Consistency

- [x] Are monetary values kept in decimal arithmetic through calculation and storage?

  `ChargeCalculator` uses `BigDecimal` and applies half-up rounding to the final
  parcel amount. Registration sums these returned amounts, and the DynamoDB
  adapter writes `totalCharge` using `toPlainString`. Tariff mapping passes
  through the numeric parameters without an intermediate rounding step.

- [x] Are raw manifests passed as bytes rather than rebuilt from parsed objects?

  The controller passes the request's `byte[]` into registration.
  `S3ManifestArchive.archive` uses `RequestBody.fromBytes`, and retrieval passes
  back the fetched bytes.

#### Code Formatting

- [x] Do indentation and braces make the nested failure path readable?

  The clean-up attempt and its catch block are visibly nested inside the
  index-write catch block. The compact `try` line could be expanded for
  consistency with the surrounding code.

- [x] Are methods separated clearly enough to distinguish storage operations?

  `S3ManifestArchive` separates `archive`, `fetch` and `remove`, with short
  descriptions of their purposes.

- [ ] Are test-related TODO comments still consistent with the current project?

  Existing `TODO: test` comments need reviewing against the saved tests.

### 1.2 Issues Identified

#### Missing Recovery after Cleanup Failure

The registration code catches and records the clean-up exception, but no further
recovery step follows. The unresolved archive state is not explicitly tracked
there. This missing recovery path is a possible explanation for the earlier
R-A6 failure in the [Archiving report](test-results/2026-12-07-ci-47938774857/functional-coverage/surefire-reports/de.campusshop.dispatch.system.ManifestWorkflowSystemTest$Archiving.txt).
The test's failure control throws before calling the real deletion method;
the finding concerns service recovery rather than the SDK delete request.

**Future work — code refinement:** define how unresolved clean-up is identified
and recovered, then check the affected behaviour against the existing
final-state expectation. Retrying may help temporary failures, but persistent
failures still need a recovery policy. This refinement has not been implemented.

#### Outdated Test TODOs

[`S3ManifestArchive`](https://github.com/lol0lOl0lol/ilp-cw2/blob/86600d4f69e3c56e8a179ff3bd9e3a2d4ebf2d50/src/main/java/de/campusshop/dispatch/repository/S3ManifestArchive.java#L34-L72)
still contains `TODO: test` comments even though saved tests exercise these
operations. The comments may now mislead a reader about what remains to do
and should be updated.

These proposed refinements have not been implemented.

## 2. CI Pipeline

### 2.1 Pipeline Design

The [workflow](../.github/workflows/st-ci.yml) uses GitHub Actions on pushes and
pull requests targeting `master`. It can also be started manually and uses
the existing selected-test runner. Code review remains a separate manual activity.

The pipeline has two jobs:

- **Functional tests and coverage:** run the selected suite, including
  retained supporting checks, with the fixed seven-class JaCoCo configuration.
  Maven compiles the application and tests before executing them.
- **Separate timing checks:** selected through the manual `run_timing` option.
  Run the six timing workloads without JaCoCo on a separate runner. This keeps
  timing apart from coverage; a shared cloud runner still does not reproduce
  the original local measurement environment.

Each job checks out the source and uses Java 21/Maven 3.9.9 and
LocalStack 3 containers. The runner creates a dedicated
network and LocalStack container, checks S3/DynamoDB readiness, and supplies
`ST_INTEGRATION_AWS_ENDPOINT` to the test process. The tests create isolated
resources and use their controlled tariff HTTP server.

### 2.2 Automated Execution and Evidence

The runner records source hashes, runtime and image information, test logs and
Surefire reports. Coverage is generated in a separate Maven command after the
tests, including when assertions fail. Timing retains its samples and conditions.
The test exit code is preserved, and the runner cleans up the resources it created.

I check the executed classes, totals and skipped cases in the Surefire reports,
alongside Maven's exit record and the JaCoCo report. Skipped cases do not count
as executed tests.

Artifact upload runs even after test failure. Artifacts are
named by workflow run and attempt, so separate runs are not confused. The
GitHub run identifies the tested commit and workflow reference.

### 2.3 Evaluation and Validation Status

Reusing the runner reduces differences between local and CI execution. Dedicated
resources and recorded conditions help repeatability. The saved reports let me
check whether all selected tests ran, including the conditional system tests.

Docker/image availability and Maven downloads can still block execution.
LocalStack and controlled tariffs do not establish production AWS or live tariff
behaviour. Test selection needs reviewing when the suite changes, and cloud timing results need
their own environment record and interpretation.

The observed run and its reports are evaluated in [Section 4](#4-ci-pipeline-validation).

### 2.4 Tool References

- [PowerShell on GitHub-hosted runners](https://docs.github.com/en/actions/tutorials/build-and-test-code/powershell)
- [Manual workflow inputs](https://docs.github.com/en/actions/how-tos/write-workflows/choose-when-workflows-run/trigger-a-workflow)
- [Checkout action](https://github.com/actions/checkout)
- [Artifact upload](https://github.com/actions/upload-artifact)

## 3. Test Automation

### 3.1 Automated Activities

The [pipeline](#2-ci-pipeline) invokes the existing
[test runner](run-cad-integration.ps1). Each test sets up its inputs and
collaborators, calls the component or HTTP endpoint, and uses assertions to
check the predefined expected results. JUnit runs the cases, and JaCoCo records
structural coverage. The runner collects the reports for manual reading.

The CI configuration was prepared with AI assistance.

### 3.2 Evaluation of the Automation

For me, reducing repeated operations and keeping the results are both useful.
I do not need to configure the test endpoint, start the isolated storage
environment and run each test class manually every time. Logs, reports, source
hashes and environment records are collected together, so I can inspect a
failure afterwards and relate it to the tested version.

There is still a maintenance cost. The runner, workflow and test selection
need reviewing when the suite changes, and image or dependency downloads can
block execution. Execution and coverage collection are automated; choosing
requirements, reviewing the test oracles, evaluating adequacy and explaining
failures remain manual work. The
[code review](#1-code-review) complements the automated checks when examining
the missing recovery behaviour.

## 4. CI Pipeline Validation

### 4.1 Execution Evidence

The first [hosted run](https://github.com/lol0lOl0lol/ilp-cw2/actions/runs/47938774857)
was triggered by a push of commit `ef29724` to `master` on 7 December 2026.
The following evidence links point directly to files extracted from the
[downloaded ZIP](test-results/2026-12-07-ci-47938774857/st-functional-coverage-47938774857-1.zip).

- **Build and execution:** image preparation succeeded. The
  [Maven log](test-results/2026-12-07-ci-47938774857/functional-coverage/maven-test.txt)
  records compilation of the application and tests for Java 21, followed by
  65 unit, 8 integration and 10 system cases. No selected tests were skipped.
- **Test outcomes:** 82/83 passed, with 1 assertion failure and 0 execution
  errors. The system-level
  [Calculation report](test-results/2026-12-07-ci-47938774857/functional-coverage/surefire-reports/de.campusshop.dispatch.system.ManifestWorkflowSystemTest$Calculation.txt)
  records 4/4 passed, while the
  [Archiving report](test-results/2026-12-07-ci-47938774857/functional-coverage/surefire-reports/de.campusshop.dispatch.system.ManifestWorkflowSystemTest$Archiving.txt)
  records 5/6 passed. Its `failedRegistrationLeavesNoArchiveWhenCompensationFails`
  test still found a residual S3 archive, corresponding to R-A6. The
  [Maven exit record](test-results/2026-12-07-ci-47938774857/functional-coverage/maven-exit-code.txt)
  contains `1`, and the workflow retained its failed status.
- **Coverage:** report generation succeeded after the test failure. The
  [coverage report](test-results/2026-12-07-ci-47938774857/functional-coverage/coverage/index.html)
  contains 185/217 lines and 13/16 branch outcomes, matching the saved local
  report for the same configured classes.
- **Report retention:** artifact upload succeeded after the test failure.
  The extracted logs, individual test reports and coverage HTML remain available
  for manual reading.

### 4.2 Evaluation of the Pipeline

The observed behaviour agrees with the design in [Section 2](#2-ci-pipeline).
The unchanged application still fails R-A6, so a failed test step is the expected
outcome. The pipeline reports that failure while keeping the logs and coverage
available for inspection. This supports the pipeline's failure reporting and
evidence retention; R-A6 remains unmet.

This evidence covers the push-triggered functional/coverage job. The manual and
pull-request triggers were not exercised in this run. The optional timing job
was unselected, so this run provides no new timing measurements.
