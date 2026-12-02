# ChargeCalculator: first ST test

Date: 2 December 2026. **1 test passed; 0 failures, 0 errors, 0 skipped.**

- Test: `ChargeCalculatorTest.calculatesChargeWithFuelSurcharge`.
- Requirements: C1 and Q1; normal pricing with a non-zero surcharge.
- Input: base fee 4.50, price per kilogram 1.20, surcharge 0.10, weight 2.50 kg.
- Independent expected amount: `(4.50 + 1.20 × 2.50) × 1.10 = 8.25`.
- Command: `mvn -B -ntp -Dtest=ChargeCalculatorTest clean test`.
- Environment: Java 21 / Maven 3.9.9 in the recorded official container image.
- Source and test code were not edited during this review; the pre/post source hashes matched.

This focused run checks the first normal-price example. Rounding boundaries,
zero surcharge and aggregation remain planned. The earlier ten-test baseline was
not rerun as part of this focused check.

## Evidence

- [Console output](maven-test.txt)
- [Surefire XML](surefire-reports/TEST-de.campusshop.dispatch.service.ChargeCalculatorTest.xml)
- [Environment](java-maven-environment.txt)
- [Source manifest](source-manifest.json)
- [Structured result and source verification](result.json)
- [Execution script](run-in-container.sh)
- [Docker command](docker-command.json)
- [Image metadata](docker-image.json)
