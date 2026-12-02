# Existing-suite baseline: 1 December 2026

**Result: 10 tests passed; 0 failures, 0 errors, 0 skipped.**

## Tested source and environment

- Git commit: `1dd843fb2247d59e92159e96683bae26a8f030dc`. The source hashes identify the exact tested files.
- Maven command: `mvn -B -ntp clean test`.
- Runtime/compiler: Eclipse Temurin OpenJDK 21.0.7+6; compilation used release 21.
- Maven: 3.9.9. Spring Boot: 3.4.1.
- Environment: Linux container on Docker Desktop; Docker Engine 29.9.3.
- Image tag: `maven:3.9.9-eclipse-temurin-21`.
- Image ID used for execution: `sha256:3a4ab3276a087bf276f79cae96b1af04f53731bec53fb2e651aca79e4b10211e`.
- Image repository digest: `maven@sha256:3a4ab3276a087bf276f79cae96b1af04f53731bec53fb2e651aca79e4b10211e`.
- Maven started: `2026-12-01T23:44:13Z`; finished: `2026-12-01T23:44:37Z` (UTC).
- Maven's reported build duration: 23.663 seconds, including build activity.
- The container copied `pom.xml` and `src/` from a read-only mount into its temporary working directory. Reports were saved separately. The container was automatically removed after execution.
- All 51 recorded source/build files matched their pre-run SHA-256 hashes after execution.

## Results

| Test class | Tests | Failures | Errors | Skipped |
| --- | --- | --- | --- | --- |
| `SimulationTariffClientTest` | 2 | 0 | 0 | 0 |
| `ShipmentApiIntegrationTest` | 4 | 0 | 0 | 0 |
| `ShipmentRegistrationServiceTest` | 4 | 0 | 0 | 0 |
| **Total** | **10** | **0** | **0** | **0** |

## Scope and interpretation

This establishes the starting result of the existing automated suite before new
ST tests are added. The three classes cover simulated tariff lookup, registration
with mocked tariff/storage dependencies, and an in-process MockMvc API workflow
using the `inmemory` profile and simulated tariffs.

The real HTTP tariff client and S3/DynamoDB adapters remain outside this run's
scope. LocalStack was not started for this suite. The 100 ms HTTP response-time
requirement and structural coverage have not been measured. The reported build
duration is not an API response-time measurement.

The console output includes Mockito's agent self-attachment notice and a JVM
class-data-sharing warning. Neither prevented this Java 21 run from passing; the
original build configuration was retained.

## Evidence and reproduction

- [Console output](maven-test.txt)
- [Java and Maven versions](java-maven-environment.txt)
- [Surefire reports](surefire-reports/)
- [Structured results](result.json)
- [Pre-run source manifest](source-manifest.json)
- [Post-run source verification](source-verification.json)
- [Container execution script](run-in-container.sh)
- [Docker argument array](docker-command.json)
- [Docker image metadata](docker-image.json)
- [Docker environment](docker-environment.json)

To reproduce the same approach, use the recorded image digest, mount the project
read-only at `/source`, mount a new writable evidence directory at `/evidence`,
place the execution script there, and invoke it with `/bin/sh`. Use a fresh output
directory for each run so previous reports are preserved.
