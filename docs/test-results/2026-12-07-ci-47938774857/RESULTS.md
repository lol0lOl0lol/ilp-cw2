# First Hosted CI Run

- **Run:** [GitHub Actions #1](https://github.com/lol0lOl0lol/ilp-cw2/actions/runs/47938774857), attempt 1, triggered by a push to `master` on 7 December 2026.
- **Tested commit:** `ef297249e371c69f242107fe205dd4ac4798e149`.
- **Overall result:** failure. The functional test step preserved Maven exit code `1`; execution checking and artifact upload both succeeded.
- **Test interval:** 22:54:11–22:54:39 UTC. The whole workflow took 1 minute 27 seconds, including preparation and report upload.

## Test Results

- **Unit:** 65/65 passed.
- **Integration:** 8/8 passed.
- **System:** 9/10 passed.
- **Total:** 82/83 passed, 1 assertion failure, 0 execution errors and 0 skipped tests.

The failed test was `ManifestWorkflowSystemTest.Archiving.failedRegistrationLeavesNoArchiveWhenCompensationFails`. The S3-empty assertion at line 184 found one residual manifest after the controlled index-write and cleanup failures. Its original `A4` label corresponds to the current **R-A6**. This reproduces the retained local failure; the production implementation and test oracle were not changed.

## Coverage and Pipeline Behaviour

The fixed seven-class report records **185/217 lines** and **13/16 branch outcomes**, matching the saved local report. JaCoCo report generation succeeded even after the test failure. The 13/16 figure is the complete configured report, not a new automatic calculation of the retrospective 10/10 focused classification.

The execution checker confirmed all 83 selected cases and the expected classes, with no skipped cases or report problems. The failed test step remained failed. The optional timing job was intentionally unselected for this push, so this run provides no new timing measurements. Pull-request and manual triggers have not been exercised by this run.

## Saved Evidence

- [Execution check](functional-coverage/ci-execution-check.json)
- [Maven test log](functional-coverage/maven-test.txt)
- [Surefire reports](functional-coverage/surefire-reports/)
- [Coverage HTML](functional-coverage/coverage/index.html)
- [GitHub run metadata](run.json), [jobs](jobs.json) and [artifact metadata](artifacts.json)
- Original downloaded archive: `st-functional-coverage-47938774857-1.zip`

The downloaded ZIP's SHA-256 matches GitHub's published artifact digest:

`175ea106df28b4d7204548e7b16615a9c2d3ee947a6445a9dcbaf04ce211d30b`

The ZIP and extracted report files are retained unchanged. These are hosted CI results, separate from the original local functional and timing evidence.
