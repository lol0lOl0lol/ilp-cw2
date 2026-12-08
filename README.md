# CampusShop DataHub: Dispatch Manifest Hub

A Java 21 / Spring Boot REST service developed for ILP Coursework 2 and used for
this Software Testing portfolio. It registers parcel shipments, obtains tariffs
through HTTP, archives original manifest bytes in S3 and stores summaries in
DynamoDB. LocalStack provides local S3/DynamoDB emulation.

This project is based on the supplied ILP CW2 starter. Focused ST work covers
[charge calculation and raw-manifest archiving/retrieval](#requirements-selected-for-focused-testing).
[Other project requirements](#other-project-requirements) provide the wider context.

## Use of AI

AI assistance is used to develop and review tests and supporting documentation
for the Software Testing portfolio, and to improve the fluency and precision of
written explanations.
AI will not be used to write or modify code for submission to ILP coursework.

## Dependencies and environment

Versions are defined in [pom.xml](pom.xml), and service configuration in
[docker-compose.yml](docker-compose.yml).

| Dependency | Role in the project |
| --- | --- |
| Java 21 | Compilation and application runtime. |
| Spring Boot 3.4.1 | HTTP handling, JSON processing, validation and health checks. |
| External tariff REST service | Provides pricing parameters through `GET /tariffs/{tariffCode}`. |
| AWS SDK for Java v2 (2.29.52) | Accesses S3 and DynamoDB through configured endpoints. |
| Amazon S3 | Stores original manifest bytes. |
| Amazon DynamoDB | Stores shipment summaries and archive keys, with indexes for duplicate checks and carrier listings. |
| LocalStack 3 | Emulates S3/DynamoDB; the `inmemory` profile instead uses in-process stores. |
| Docker and Docker Compose | Run the application and dependencies; `aws/init.sh` provisions local storage resources. |
| Maven and the Maven Wrapper | Resolve dependencies, compile, test and package the application. |

## Testing tools

| Tool | Role |
| --- | --- |
| JUnit 5 | Defines tests run through Maven Surefire. |
| AssertJ | Checks expected amounts, fields, bytes and stored state with assertions. |
| Mockito | Controls collaborators/failures and verifies interactions. |
| MockMvc | Checks Spring MVC request handling in-process. |
| LocalStack | Provides isolated S3/DynamoDB emulation for system checks. |
| JaCoCo | Configured during ST work to collect line/branch coverage through the optional `coverage` profile. Run separately from timing tests. |

Test source is organised under `src/test/java/de/campusshop/dispatch/`:

| Directory | Scope |
| --- | --- |
| `unit/` | Isolated calculation, services, mapping and adapters. |
| `integration/` | Tariff HTTP/configuration/mapper interactions and MVC with in-memory storage. Shared scaffolding is in `integration/support/`. |
| `system/` | Full application HTTP workflows with LocalStack, and separate timing checks. |

The [selected-test runner](docs/run-cad-integration.ps1) runs functional, coverage
or separate timing checks and saves the evidence under `docs/test-results/`. It supplies
`ST_INTEGRATION_AWS_ENDPOINT`, without which both system classes are skipped.
Timing runs separately from coverage; ordinary runs exclude timing-tagged tests.

| Evidence | Outcome |
| --- | --- |
| [Original baseline](docs/baseline/2026-12-01-java21/RESULTS.md) | 10 passed; historical source and package names. |
| [Calculation and Archiving functional tests and coverage](docs/test-results/2026-12-02-ca-functional-01/RESULTS.md) | 82 passed, 1 failed. |
| [System timing](docs/test-results/2026-12-02-ca-timing-01/RESULTS.md) | 5 passed, 1 failed. |
| [CI execution and saved reports](docs/LO5-review-and-ci.md#41-execution-evidence) | 82 passed, 1 failed; report upload succeeded. |

Portfolio documents:

- [LO1: selected requirements](docs/LO1-selected-requirements.md)
- [LO2: test plan and instrumentation](docs/LO2-test-plan.md)
- [LO3: testing results and evaluations](docs/LO3-testing-results-and-evaluations.md)
- [LO4: evaluation of the testing process](docs/LO4-testing-process-evaluation.md)
- [LO5: code review and automated testing](docs/LO5-review-and-ci.md)

Detailed measurement conditions are in the [timing test plan](docs/timing-test-plan.md).

## Requirements

Original requirements come from the ILP CW2 specification, which remains the
authoritative source. ST quality targets are identified separately below.

### Requirements selected for focused testing

<a name="selected-requirements-summary"></a>

**Summary**

- **Calculation:** parcel charges, shipment totals and `UNRATED` handling.
- **Archiving:** unchanged raw manifests, retrieval and failed-write clean-up.

The [selected requirements](docs/LO1-selected-requirements.md) define these behaviours
and the monetary accuracy, byte fidelity, response-time and qualitative criteria.
Test source and saved reports keep their original short labels: old `A3` maps
to `R-A5` (retrieval), and old `A4` to `R-A6` (failed-registration clean-up).

Sources: calculation — ILP sections 2.2 and 3; archiving — sections 2.1, 4.0–4.1;
maintainability/testability — sections 3.2 and 4.3. The 100 ms target is selected
for ST, under the linked timing conditions; it is not an ILP response-time limit.

### Other project requirements

These describe wider application behaviour outside focused ST evaluation;
existing tests may still exercise them.

| ID | Area | Requirement summary | ILP source |
| --- | --- | --- | --- |
| O1 | Input validation | Reject invalid JSON, identifiers, carrier fields, dates, tariff codes or weights with 400 before storage writes. | Sections 2.1–2.2; Appendix E |
| O2 | Duplicate prevention | Check `manifest-index`; reject duplicate manifests with 409/`DUPLICATE_MANIFEST` without new records. | Sections 3.3 and 4.0 |
| O3 | Registration metadata | Generate a shipment UUID, timestamp and `REGISTERED` state; return 201 with a `ShipmentRecord`. | Sections 2.2 and 3.3 |
| O4 | Summary queries | Return indexed shipment metadata, count, total and archive key, or 404; summaries omit parcel details. | Sections 2.1–2.2 and 4.2 |
| O5 | Carrier listings | Use `carrier-dispatch-index`, consume all pages and order shipments by dispatch date. | Sections 2.1 and 4.2; Appendix D |
| O6 | Errors and logging | Return specified problem responses and contextual logs without exposing secrets. | Section 2.2; Appendix E |
| O7 | Architecture | Separate controllers, services and external access; configure tariff access and map external data internally. | Sections 1, 3.2 and 4.3 |
| O8 | Storage configuration | Configure AWS access and pre-created resources; use `GetItem`/`Query` rather than `Scan` for application lookups. | Sections 4–4.3; Appendix A |
| O9 | Runtime | Expose health, honour `SERVER_PORT`, accept unauthenticated requests and run against configured external dependencies. | Sections 2.1 and 5; Appendices A and G |
| O10 | Original ILP testing/delivery | Supply the specified component/API tests, avoid the live external tariff service in automated tests, and provide the image/source and local dry run. | Section 5; Appendices F–G |

**D1–D3 — Shipment deletion:** the application's chosen policy removes both archive
and index, returning 204; unknown references return 404 and unexpected failures
return 500. This functionality remains outside focused ST testing. Source: ILP
section 2.1 and Appendix E.

## Implementation structure

| Package | Responsibility |
| --- | --- |
| `controller` | HTTP requests, responses and error handling |
| `service` | Validation, registration, pricing and query coordination |
| `client` | External HTTP tariffs and local simulated tariffs |
| `repository` | S3/DynamoDB access and in-memory replacements |
| `mapper`, `dto`, `model` | Data mapping, request/response types and domain data |
| `config` | Runtime configuration and dependency selection |

## HTTP endpoints

| Method | Path | Purpose |
| --- | --- | --- |
| POST | `/dispatch/manifests` | Register a manifest; 201 on success |
| GET | `/shipments/{shipmentRef}` | Retrieve a shipment summary |
| GET | `/shipments/{shipmentRef}/manifest` | Retrieve the original request bytes |
| GET | `/carriers/{carrierId}/shipments` | List shipments, oldest dispatch date first |
| DELETE | `/shipments/{shipmentRef}` | Delete the archive and shipment index |
| GET | `/actuator/health` | Check application health |

## Build and test

Use JDK 21 with `JAVA_HOME` configured. The Maven wrapper downloads Maven and
dependencies as needed. From the repository root, on Windows PowerShell:

```powershell
.\mvnw.cmd clean test
.\mvnw.cmd clean package
```

On macOS, Linux or Git Bash:

```bash
./mvnw clean test
./mvnw clean package
```

## Run locally without Docker

On Windows PowerShell:

```powershell
.\mvnw.cmd "spring-boot:run" "-Dspring-boot.run.profiles=inmemory" "-Dspring-boot.run.arguments=--tariff-service.mode=simulation"
```

On macOS, Linux or Git Bash:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=inmemory -Dspring-boot.run.arguments=--tariff-service.mode=simulation
```

The default health endpoint is `http://localhost:8080/actuator/health`. This mode
uses in-memory persistence and an in-process tariff simulation.

## Run with LocalStack and the HTTP tariff service

Use Docker with Compose v2:

```bash
docker compose up --build
```

The supplied configuration uses host ports 8080 for the application, 8082 for the
tariff service and 4566 for LocalStack. The Compose initialisation step creates
the bucket, table and indexes; the application reads and writes those resources.
Manual request examples are in `http/dispatch-manifest-hub.http`.

Configuration is defined in [application.yml](src/main/resources/application.yml)
and [docker-compose.yml](docker-compose.yml). External settings include
`SERVER_PORT`, `SPRING_PROFILES_ACTIVE`, `TARIFF_SERVICE_URL`, `TARIFF_SERVICE_MODE`,
`AWS_ENDPOINT`, `AWS_REGION`, `MANIFEST_ARCHIVE_BUCKET` and `SHIPMENT_TABLE`.
LocalStack credentials default to the dummy value `test`; supply real credentials
outside version control when using a different environment.

## Docker delivery and supplied checks

Build the application image with:

```bash
docker build -t ilp:cw2 .
```

The Dockerfile skips tests during packaging; use [Build and test](#build-and-test)
for test execution.
