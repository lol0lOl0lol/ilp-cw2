# C2: shipment total aggregation

Date: 2 December 2026. **34 executed cases passed; 0 failures, 0 errors, 0 skipped.**
This includes four new C2/Q1 cases, twenty calculator cases and the original ten.

Command: `mvn -B -ntp clean test`.
Environment: Eclipse Temurin Java 21 / Maven 3.9.9 in the recorded container image.

## New checks

The existing `ShipmentRegistrationServiceTest` contains one additional
parameterised method with four input rows. The original four tests remain in
place; the service test class now executes eight cases. The new method uses the
existing valid manifest and matching raw JSON, with weights 2.5 and 0.8 kg.

All rows use synthetic, controlled tariffs with base fee 1.23 for both parcels.
The expected values below are independent literals, not computed by the service
or calculator during the assertion.

| Price/kg | Surcharge | Expected first charge | Expected second charge | Expected total |
| --- | --- | --- | --- | --- |
| 0.010 | 0.00 | 1.26 | 1.24 | 2.50 |
| 0.005 | 0.00 | 1.24 | 1.23 | 2.47 |
| 0.000 | 0.00 | 1.23 | 1.23 | 2.46 |
| 0.010 | 0.10 | 1.38 | 1.36 | 2.74 |

The first row distinguishes rounding each parcel from rounding only the sum:
1.255 -> 1.26 and 1.238 -> 1.24 give 2.50, whereas rounding 2.493 gives 2.49.
The second row exercises the opposite direction: 1.2425 -> 1.24 and 1.234 -> 1.23
give 2.47, whereas rounding 2.4765 gives 2.48. The remaining rows check exact-cent
aggregation and aggregation after applying a surcharge.

Each case checks individual charges, parcel numbering and rated status, parcel
count, response total and the total/count passed to `ShipmentRepository.put`.
The captured index item must identify the returned shipment.

## Scope

The service, calculator and mapper are real; tariff, archive and shipment
repository dependencies are Mockito mocks. Capturing the index write establishes
the value supplied to the repository, not physical DynamoDB persistence.
All-UNRATED service checks and real storage interactions remain planned.

The new ST test was written with AI assistance at the user's request. Changes
are in the ST working copy. Production files match the baseline hashes, and all
recorded source hashes matched before and after execution.

## Evidence

- [Tested source snapshot](tested-ShipmentRegistrationServiceTest.java.txt)
- [Console output](maven-test.txt)
- [Service Surefire XML](surefire-reports/TEST-de.campusshop.dispatch.service.ShipmentRegistrationServiceTest.xml)
- [Structured class totals and case names](result.json)
- [Java and Maven environment](java-maven-environment.txt)
- [Source manifest](source-manifest.json)
- [Execution script](run-in-container.sh)
- [Docker command](docker-command.json)
- [Image metadata](docker-image.json)
