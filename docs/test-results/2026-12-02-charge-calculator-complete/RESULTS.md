# ChargeCalculator unit tests and regression results

Date: 2 December 2026. **30 tests passed: 20 ChargeCalculator cases and the 10
existing tests. Failures: 0; errors: 0; skipped: 0.**

Command: `mvn -B -ntp clean test`.
Environment: Eclipse Temurin Java 21 / Maven 3.9.9 in the recorded container image.

## ChargeCalculator coverage of C1/Q1

| Test group | Executed cases | Purpose |
| --- | --- | --- |
| Base fee only | 1 | Exact-cent output with zero variable fee and surcharge |
| Formula with fuel surcharge | 3 | Different tariffs and fractional weights, with independent expected amounts |
| Weight charge without surcharge | 1 | Zero surcharge |
| Fuel surcharge with zero price per kilogram | 1 | Apply the surcharge to the base fee |
| HALF_UP rounding | 10 | Exact cents; below, at and above half-cent thresholds; carry into the next integer |
| Fractional-weight rounding boundaries | 3 | Produce 1.234, 1.235 and 1.236 from two-decimal tariff fields |
| Rounding after the surcharge | 1 | Reject premature rounding of the subtotal |
| **Total** | **20** | |

Each case checks the numeric amount and an output scale of two. Decimal inputs
are constructed from strings. All weights are positive. The suite uses real
ChargeCalculator instances without Spring, mocks or network access. Expected
values are literal values independently derived from the specification; the
assertion helper only builds fixtures, invokes the calculator and checks results.

The test class has seven test methods, including three parameterised methods.
Twenty denotes executed cases, not twenty independently written methods.

## Review and changes

The earlier review run recorded two failed assertions caused by expected-value
scale (4.5 versus 4.50), plus reversed rounding names and zero-weight fixtures.
This version fixes those test-design issues and removes the completed TODOs,
stale placeholder description and unused imports. The most recent local draft
also had an unfinished BigDecimal.valueOf() call, which was replaced as part of
the completed fixture setup. No pricing implementation change was needed.

Changes are confined to the ST working copy. This completed test suite was written
with AI assistance at the user's request. It is not an amendment to the original
ILP submission.

All recorded source hashes matched before and after this execution. Production
source hashes also matched the baseline. Shipment aggregation (C2), UNRATED
service behaviour (C3), real HTTP/storage interactions, response time and structural
coverage require their separate planned checks; these results concern C1/Q1.

## Evidence

- [Tested source snapshot](tested-ChargeCalculatorTest.java.txt)
- [Console output](maven-test.txt)
- [Surefire XML for ChargeCalculator](surefire-reports/TEST-de.campusshop.dispatch.service.ChargeCalculatorTest.xml)
- [Structured totals, class results and case names](result.json)
- [Java and Maven environment](java-maven-environment.txt)
- [Source manifest](source-manifest.json)
- [Execution script](run-in-container.sh)
- [Docker command](docker-command.json)
- [Image metadata](docker-image.json)
