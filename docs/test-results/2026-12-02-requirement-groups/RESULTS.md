# Requirement-based test grouping

Date: 2 December 2026. **34 executed cases passed; 0 failures, 0 errors, 0 skipped.**

Command: `mvn -B -ntp clean test`.
Environment: Eclipse Temurin Java 21 / Maven 3.9.9 in the recorded container image.

## Organisation

- `ChargeCalculatorTest`: class display name C1/Q1; no redundant nesting for its single requirement group.
- `ShipmentRegistrationServiceTest`: nested C (calculation/totals), A (archive clean-up) and O (duplicate prevention) groups. Common setup and helpers remain in the enclosing class.
- `ShipmentApiIntegrationTest`: a cross-requirement C/A/D workflow group and an O group for validation, duplicates and health. The combined workflow remains one test.
- `SimulationTariffClientTest`: class display name C, explicitly described as test support.
- Q1 is a cross-cutting attribute; tests are not duplicated into a separate Q group.
- The additional ST section marker and pending C/A TODOs are preserved within their relevant groups. Placeholder files remain without executable tests.

## Execution results

| Reported class or group | Executed cases |
| --- | --- |
| `SimulationTariffClientTest` | 2 |
| `ShipmentApiIntegrationTest$OtherRequirements` | 3 |
| `ShipmentApiIntegrationTest$SelectedRequirementWorkflow` | 1 |
| `ChargeCalculatorTest` | 20 |
| `ShipmentRegistrationServiceTest$ChargeCalculation` | 6 |
| `ShipmentRegistrationServiceTest$ManifestArchiving` | 1 |
| `ShipmentRegistrationServiceTest$OtherRequirements` | 1 |
| **Total** | **34** |

The XML reports include zero-test enclosing containers for the nested suites;
executed cases are reported under their nested classes. Summing the reports gives
34, matching the pre-refactor suite. Test-case names and invocation counts were
also compared with the preceding run and matched exactly. Existing test bodies,
assertions and parameter rows were preserved; display metadata and group paths
changed. Source hashes matched before and after execution.

Earlier reports are retained as historical evidence. New nested class paths use
`$GroupName` in Surefire reports; they should not be substituted into older reports.
This refactor changes organisation, not testing scope or evidence of unimplemented
requirements. Production code and README headings/reference anchors were unchanged.

## Evidence

- [Structured results, case names and comparison](result.json)
- [Console output](maven-test.txt)
- [Surefire reports](surefire-reports/)
- [Java and Maven environment](java-maven-environment.txt)
- [Source manifest](source-manifest.json)
- [Execution script](run-in-container.sh)
- [Docker command](docker-command.json)
- [Image metadata](docker-image.json)

Snapshots of all four organised test classes are retained in this directory.
