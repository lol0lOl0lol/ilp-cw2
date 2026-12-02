# Structural coverage for the selected requirements

Defined on 2 December 2026 before measurement. Status: collection configured;
numerical results and uncovered-branch review pending.

## Fixed reporting scope

The `coverage` Maven profile uses JaCoCo 0.8.16 and reports seven production
classes, including their generated lambda methods:

| Class | Relevant behaviours to review with the report |
| --- | --- |
| `ChargeCalculator` | C1 formula and rounding; straight-line code may have no branches |
| `ShipmentRegistrationService` | C2–C3 rated/unrated contribution and parcel iteration; A2 ordering and A4 cleanup |
| `ShipmentQueryService` | A3 found/missing archive; D1–D3 lookup, removal and propagated failures |
| `ManifestMapper` | C3 rated/unrated fields; C2 summary values |
| `RestTariffClient` | C1/C3 valid tariff, null body and HTTP/transport failures |
| `S3ManifestArchive` | A1/A3 byte write/read, missing key and failures; D1/D3 removal |
| `DynamoShipmentRepository` | C2 stored amounts; A2 index write/read; D1/D3 removal |

Agent/report scope is fixed in `pom.xml`. Controllers, configuration, DTOs,
validation, in-memory adapters and simulation are outside this structural report.
Exclusion limits the conclusion; it does not establish correctness. HTTP tests
still exercise controllers and configuration.

These classes also contain supporting O-area code, such as duplicate checks and
carrier listing. Those branches stay in the class totals. Do not remove uncovered
methods to inflate coverage or add unrelated tests merely to raise a percentage.
Record their status separately during review.

Additional standalone O2/O5 query unit tests were removed on 2 December to retain
the agreed focus. Original baseline tests and D1's deletion/listing check remain.
The seven-class reporting denominator is unchanged; missed supporting branches
will be reported rather than hidden or used to justify unrelated new tests.

## Adequacy and interpretation

- Functional adequacy: every C/A/D check in the LO2 plan needs an independently
  justified oracle, including abnormal paths. A failing assertion remains a
  failure even if all branches execute.
- Structural review target: exercise both outcomes of each reachable conditional
  relevant to C/A/D. For every missed outcome, record its location, relevance,
  feasibility and whether another test would add useful evidence. This target
  is defined before measurement.
- Report actual covered/missed line and branch counts, by class and in total,
  over the **fixed seven classes**. No arbitrary percentage build gate is imposed;
  explain any shortfall against the relevant-branch target.
- Zero reported branches means branch coverage **not applicable**, not a fabricated
  100%. Formula and rounding behaviour still require functional tests.
- JaCoCo counts `if`/`switch` branches, not exception handling. A4 compensation
  and D3 storage exceptions need explicit tests regardless of the percentage.
- Executing control-flow elements does not guarantee finding all faults: assertions
  may be missing or their expected values wrong.

## Execution and evidence

For a selected group, choose a fresh result directory:

```powershell
.\docs\run-cad-integration.ps1 -RunMode coverage -TestSelector ChargeCalculatorTest -EvidenceDirectory "$PWD\docs\test-results\coverage-calculation-01"
```

That example runs only the calculator tests. Other reporting classes legitimately
remain uncovered. For combined evidence, select the intended classes together
with a comma-separated selector. Separate percentages cannot be averaged into
overall coverage. Combined data must correspond to the same compiled source.

The runner saves source/environment records, Surefire results, `jacoco.exec` and
HTML/XML/CSV under `coverage/`. It generates the report after the test command
even on failure and preserves the original test exit code. Missing coverage XML
is a collection problem, never success. Timing-tagged tests are excluded.

For direct Maven use: run `mvn -Pcoverage -Dtest=... clean test`, then
`mvn -Pcoverage jacoco:report`, including the second command after test failure.
Do not run `clean` between those commands; it would delete execution data.

## Review record after formal execution

For every missed branch or important unmeasured exception path, record:
`class/method/location`, `outcome`, `C/A/D or supporting O`, `current test`,
`reason missed`, `impact`, and `action/deferred reason`.

No measured percentage or completed branch-gap claim exists yet. Review the
report before deciding whether additional focused tests are needed.

Tool basis: [JaCoCo Maven plugin](https://www.jacoco.org/jacoco/trunk/doc/maven.html),
[agent configuration](https://www.jacoco.org/jacoco/trunk/doc/prepare-agent-mojo.html),
[report configuration](https://www.jacoco.org/jacoco/trunk/doc/report-mojo.html),
and [counter definitions](https://www.jacoco.org/jacoco/trunk/doc/counters.html).
