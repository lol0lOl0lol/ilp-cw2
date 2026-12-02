# ChargeCalculator: rounding test review

Date: 2 December 2026. **4 tests executed: 2 passed, 2 failed; 0 errors, 0 skipped.**

Command: `mvn -B -ntp -Dtest=ChargeCalculatorTest clean test`.
Environment: Eclipse Temurin Java 21 / Maven 3.9.9 in the recorded container image.

## Observations

- `calculatesChargeWithFuelSurcharge` passed.
- `calculatesChargeRoundingDown` passed numerically, but tests 4.505 -> 4.51, which is rounding a tie up.
- `calculateChargeWithOnlyBaseFee` and `calculatesChargeRoundingUp` failed: expected `4.5`, actual `4.50`. The strict BigDecimal assertions compare scale as well as value; the implementation produced the required two decimal places.
- The 4.504 -> 4.50 case rounds down, despite its current method name.
- The rounding examples cover below and exactly at the threshold; an above-threshold value such as 4.506 is still needed for the planned three-point check.
- Several fixtures use weight zero. The manifest specification requires positive weights; use positive weights with pricePerKg zero to retain these expected charges within the valid input domain.

The source and tests were left unchanged during review. All recorded pre/post
source hashes matched. These are test-design/assertion findings; this run does
not establish a pricing implementation defect.

## Evidence

- [Tested source snapshot](tested-ChargeCalculatorTest.java.txt)
- [Console output](maven-test.txt)
- [Surefire XML](surefire-reports/TEST-de.campusshop.dispatch.service.ChargeCalculatorTest.xml)
- [Environment](java-maven-environment.txt)
- [Results and source verification](result.json)
- [Source manifest](source-manifest.json)
- [Execution script](run-in-container.sh)
- [Docker command](docker-command.json)
- [Image metadata](docker-image.json)
