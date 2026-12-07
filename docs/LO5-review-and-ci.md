# LO5 Reviews and Automated Testing

**Working status:** 5.1 and 5.2 have drafts. Sections 5.3 and 5.4 below are
frameworks to be completed. The first hosted functional/coverage run has been
verified: 82/83 passed, with the retained R-A6 failure and no skipped tests.
The optional timing job was not selected.

## 5.1 Code Review

Review date: 7 December 2026. Reviewed source: commit `86600d4f69e3c56e8a179ff3bd9e3a2d4ebf2d50`.
Method: AI-assisted individual static review, guided by R-A6 and the existing
failed system test. This is not an independent peer review.

### Scope and Review Criteria

The review focuses on `ShipmentRegistrationService.register`,
`S3ManifestArchive.remove` and the related exception response. The criteria are:

- **Requirement consistency:** does the failed registration leave no orphaned
  archive, as required by [R-A6](LO1-selected-requirements.md#r-a6--failed-registration-clean-up)?
- **Exception handling:** are both failures preserved, and is the final storage
  state handled when compensation also fails?
- **Readability and structure:** is the failure-handling flow easy to follow?

### Findings

#### Strengths

The failure-handling code is fairly easy to follow: the index write, cleanup
attempt and rethrow are grouped in one
[exception-handling block](https://github.com/lol0lOl0lol/ilp-cw2/blob/86600d4f69e3c56e8a179ff3bd9e3a2d4ebf2d50/src/main/java/de/campusshop/dispatch/service/ShipmentRegistrationService.java#L108-L115).
The original write exception is rethrown, while `addSuppressed` preserves the
cleanup exception. This keeps information about both failed operations available
for diagnosis. The
[exception handler](https://github.com/lol0lOl0lol/ilp-cw2/blob/86600d4f69e3c56e8a179ff3bd9e3a2d4ebf2d50/src/main/java/de/campusshop/dispatch/controller/ProblemReportAdvice.java#L75-L78)
logs the exception chain and returns one generic HTTP 500 response, rather than
two error messages to the client.

#### Problem: Compensation Failure Leaves an Unresolved Storage State

When the index write and cleanup both fail, the service records the cleanup
exception but has no further recovery step. The exception handling and generic
response do not explicitly identify whether an orphaned archive remains.
Readable structure and visible exceptions do not satisfy R-A6's required final
state.

[`S3ManifestArchive.remove`](https://github.com/lol0lOl0lol/ilp-cw2/blob/86600d4f69e3c56e8a179ff3bd9e3a2d4ebf2d50/src/main/java/de/campusshop/dispatch/repository/S3ManifestArchive.java#L65-L72)
issues the SDK delete request. The missing recovery policy concerns the
registration service's coordination after that operation fails, rather than
showing that the delete request itself is incorrect.

The static review identifies this missing recovery path. The
[existing failed test](https://github.com/lol0lOl0lol/ilp-cw2/blob/86600d4f69e3c56e8a179ff3bd9e3a2d4ebf2d50/src/test/java/de/campusshop/dispatch/system/ManifestWorkflowSystemTest.java#L175-L184)
provides supporting execution evidence: HTTP 500, no index entry and one residual
S3 object. Its
[failure control](https://github.com/lol0lOl0lol/ilp-cw2/blob/86600d4f69e3c56e8a179ff3bd9e3a2d4ebf2d50/src/test/java/de/campusshop/dispatch/system/ManifestWorkflowSystemTest.java#L279-L281)
throws before calling the real delete method, so the result demonstrates the
service's behaviour when compensation fails. The original A4 label in this test
corresponds to the current R-A6.

### Future Work — Code Refinement

**Status: proposed, not implemented.**

Future work could refine the recovery behaviour after failed compensation,
including how unresolved cleanup is identified and handled. Retries may help
temporary failures, but persistent storage failures need an explicit recovery
policy. Delayed deletion alone would not satisfy the current final-state oracle.
Any refinement should be checked using the retained R-A6 test and the affected
functional tests, without changing the expected result just to obtain a pass.

No production code was changed and no new tests were run for this review.

### Supporting Evidence

- [Saved functional results and retained failure](test-results/2026-12-02-ca-functional-01/RESULTS.md)
- [Earlier source inspection](Q3-inspection.md)
- [LO4 discussion of work towards the current targets](LO4-testing-process-evaluation.md#41-meeting-the-current-targets)

## 5.2 CI Pipeline

### Pipeline Design

The [workflow](../.github/workflows/st-ci.yml) uses GitHub Actions on pushes and
pull requests targeting `master`. It can also be started manually. This builds
on the [code review](#51-code-review) and the existing selected-test runner.

The pipeline has two jobs:

- **Functional tests and coverage:** run the current 83-case suite, including
  retained supporting checks, with the fixed seven-class JaCoCo configuration.
  Maven compiles the application and tests before executing them.
- **Separate timing checks:** selected through the manual `run_timing` option.
  Run the six timing workloads without JaCoCo on a separate runner. This keeps
  timing apart from coverage; a shared cloud runner still does not reproduce
  the original local measurement environment.

Each job checks out the source and prepares the same Java 21/Maven 3.9.9 and
LocalStack 3 images used by the local runner. The runner creates a dedicated
network and LocalStack container, checks S3/DynamoDB readiness, and supplies
`ST_INTEGRATION_AWS_ENDPOINT` to the test process. The tests create isolated
resources and use their controlled tariff HTTP server. No external ILP endpoint
is needed for these selected tests.

The existing runner received a portable evidence-path adjustment so the same
script can be used from Windows and the Ubuntu CI runner. Its test commands,
environment setup and cleanup behaviour are otherwise unchanged.

### Automated Execution and Evidence

The runner records source hashes, runtime and image information, test logs and
Surefire reports. Coverage is generated in a separate Maven command after the
tests, including when assertions fail. Timing retains its samples and conditions.
The test exit code is preserved, and the runner cleans up the resources it created.

The [execution check](check-ci-results.py) reads the saved reports and checks the
current suite's expected execution: **65 unit + 8 integration + 10 system cases**,
or **6 system timing cases**. It checks the selected classes, zero skipped cases,
Maven's exit record and, for coverage, a readable JaCoCo report. These counts are
specific to this test version and must be reviewed if the suite changes.

An unselected timing job is intentional. Skipped tests inside a selected job are
not accepted as execution evidence. The execution check records assertion
failures without converting the failed test step into success; R-A6 should still
be reported as failing under its existing failure scenario.

Report checking and artifact upload run even after test failure. Artifacts are
named by workflow run and attempt, so separate runs are not confused. The
pipeline also records the tested commit and workflow reference. It does not
deploy the application or modify production code.

### Evaluation and Validation Status

Reusing the runner reduces differences between local and CI execution. Dedicated
resources and recorded conditions help repeatability, while report checks help
detect a green build caused by tests being silently omitted. The known assertion
failure can exercise the pipeline's failure-reporting behaviour.

Docker/image availability and Maven downloads can still block execution.
LocalStack and controlled tariffs do not establish production AWS or live tariff
behaviour. Fixed suite counts need maintenance, and cloud timing results need
their own environment record and interpretation.

**Status:** the first [hosted run](https://github.com/lol0lOl0lol/ilp-cw2/actions/runs/47938774857)
has been verified. All 83 selected cases ran: 82 passed and the retained R-A6
assertion failed, with no errors or skipped tests. Execution checking and artifact
upload succeeded while the test step remained failed. The
[saved CI evidence](test-results/2026-12-07-ci-47938774857/RESULTS.md) records the
run, commit, reports and matching artifact digest. The optional timing job was
not selected and needs its own run if it is to be claimed as executed.

Local checks cover the runner and embedded PowerShell syntax, basic workflow
structure, and the report reader against both saved runs. The reader also rejects
missing reports and a fixture containing a skipped case. These checks do not
replace GitHub's workflow validation or an actual hosted run.

### Tool References

- [PowerShell on GitHub-hosted runners](https://docs.github.com/en/actions/tutorials/build-and-test-code/powershell)
- [Manual workflow inputs](https://docs.github.com/en/actions/how-tos/write-workflows/choose-when-workflows-run/trigger-a-workflow)
- [Checkout action](https://github.com/actions/checkout)
- [Artifact upload](https://github.com/actions/upload-artifact)

## 5.3 Test Automation

**Status: framework only — to be completed.**

### Automated Activities

TODO: Describe which testing activities are automated, how the workflow invokes
the runner, and how functional/coverage and timing execution are separated.
Refer to the pipeline details in 5.2 where useful rather than repeating them.

### Evaluation of the Automation

TODO: Evaluate repeatability, setup and maintenance costs, report collection,
and the decisions that still need human judgement.

## 5.4 CI Pipeline Validation

**Status: framework to be completed — the first hosted functional/coverage run is verified.**

### Execution Evidence

The first run's links, commit, outcomes and unchanged downloaded reports are
recorded in the [CI evidence](test-results/2026-12-07-ci-47938774857/RESULTS.md).
TODO: Use this evidence to complete the account of pipeline validation.

### Evaluation of the Pipeline

TODO: Compare the observed run with the design in 5.2. Check environment setup,
actual execution, failure propagation and report retention. Record any blocked
or unverified behaviour without presenting it as successful validation.
