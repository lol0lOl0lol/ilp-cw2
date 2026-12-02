# C/A functional and coverage results — 2 December 2026

Java 21 / Maven 3.9.9; selected source and image identities are recorded alongside this report.
Production source is unchanged. This run uses the reorganised test packages; baseline reports retain their original package names.

## Test outcomes

| Level | Cases | Passed | Failures | Errors | Skipped |
| --- | ---: | ---: | ---: | ---: | ---: |
| unit | 65 | 65 | 0 | 0 | 0 |
| integration | 8 | 8 | 0 | 0 | 0 |
| system | 10 | 9 | 1 | 0 | 0 |

Total: **83 cases, 82 passed, 1 failed, 0 errors, 0 skipped**. These are discovered cases, including parameter rows, not 83 independently handwritten methods.

## Retained A4 failure

`ManifestWorkflowSystemTest.Archiving.failedRegistrationLeavesNoArchiveWhenCompensationFails` fails the no-orphan assertion. With index write and compensating archive removal both failing, the response is 500, the index count is zero, but one S3 object remains. The expected result follows A4; it has not been changed to accept the implementation. No business repair is made.

The expected injected exceptions also produce ERROR log entries; those entries are not additional failed test cases.

## Fixed seven-class structural scope

| Metric | Covered / total | Coverage |
| --- | ---: | ---: |
| line | 185 / 217 | 85.25% |
| branch | 13 / 16 | 81.25% |

Missed branches are in `DynamoShipmentRepository`: the duplicate-existing outcome at line 111 (one branch) and the carrier-list iteration at line 126 (two branches). These are supporting O2/O5 behaviours outside focused C/A evaluation. Unexecuted lines also include independent deletion methods, now out of scope. The fixed denominator was retained; no unrelated tests were added to inflate the percentage.

`ShipmentRegistrationService` has 40/40 lines and 6/6 branches covered, yet A4 still fails. This directly illustrates why structural coverage does not establish correctness. Classes with no conditional branch counter have branch coverage not applicable. Exception handling is not counted by JaCoCo branch coverage and is checked explicitly.

## Evidence and limitations

- [Surefire XML and text](surefire-reports/) and [Maven log](maven-test.txt).
- [Coverage HTML](coverage/index.html), [XML](coverage/jacoco.xml), [CSV](coverage/jacoco.csv) and raw `jacoco.exec`.
- Source hashes, selected test classes, Java/Maven/Docker/image records and timestamps are saved in this directory.
- Test exit status is 1; report generation exited 0. Failure was preserved.
- Actual controlled HTTP and LocalStack are used; these findings do not establish live external tariff or production AWS behaviour. Timing is measured in a separate run without the coverage agent.
