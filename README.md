# CampusShop DataHub: Dispatch Manifest Hub

A Java 21 / Spring Boot REST service developed for Informatics Large Practical (ILP)
Coursework 2 and used as the system under test for the Software Testing portfolio.
It registers parcel shipment manifests, retrieves tariffs from an external HTTP
service, archives original request bytes in S3 and stores shipment summaries in
DynamoDB. LocalStack provides the local S3 and DynamoDB environment.

This project is based on the supplied ILP CW2 starter.
The coursework specification defines the expected behaviour. Further ST tests and
evaluations should be accompanied by their own execution evidence.

The [requirements selected for focused testing](#requirements-selected-for-focused-testing)
and [other project requirements](#other-project-requirements) are listed separately
below.

## Use of AI

AI assistance is used to develop and review tests and supporting documentation
for the Software Testing portfolio, and to improve the fluency and precision of
written explanations.
AI will not be used to write or modify code for submission to ILP coursework.

## Dependencies and environment

The project uses Java libraries, external services and local development tools.
Library versions are defined in [pom.xml](pom.xml); services and container settings
are defined in [docker-compose.yml](docker-compose.yml).

| Dependency | Role in the project |
| --- | --- |
| Java 21 | The language and runtime version used to compile and execute the application. The Docker build and runtime images also use Java 21. |
| Spring Boot 3.4.1 | Configures and runs the application. The Web starter supplies Spring MVC and JSON processing, the Validation starter supports request validation, and Actuator provides health checks. |
| External tariff REST service | Supplies tariff data through `GET /tariffs/{tariffCode}`. `RestTariffClient` uses Spring's `RestClient` to obtain the base fee, price per kilogram and fuel surcharge rate used by the charge calculator. Docker Compose runs the supplied reference service. |
| AWS SDK for Java v2 (2.29.52) | Supplies the `S3Client` and `DynamoDbClient` used by the storage repositories. The configured endpoint directs these clients to LocalStack during local execution. |
| Amazon S3 | Stores the original manifest bytes as JSON objects. Archive retrieval returns those bytes without adding calculated charges or rewriting the submitted JSON. |
| Amazon DynamoDB | Stores shipment summaries and the key of each archived manifest. The `manifest-index` supports duplicate checks, while `carrier-dispatch-index` supports listing a carrier's shipments in dispatch-date order. |
| LocalStack 3 | Emulates the S3 and DynamoDB services locally. It exposes AWS-compatible endpoints accessed through the AWS SDK; the separate `inmemory` profile instead replaces the repositories with in-process stores. |
| Docker and Docker Compose | Build and run the application container and coordinate the tariff service, LocalStack and an AWS CLI initialisation container. The initialisation step creates the bucket, table and secondary indexes before the application starts. |
| Maven and the Maven Wrapper | Resolve Java dependencies, compile the source, execute tests and package the Spring Boot application. The wrapper provides the project's Maven version without requiring a separate Maven installation. |

The tariff client has configurable connection and read timeouts, both defaulting
to 2,000 ms. Failed lookups return an empty result so registration can retain the
affected parcel as `UNRATED`. Tariff access and storage access are separate:
tariffs are obtained through the external REST service, while S3 and DynamoDB are
accessed through their AWS SDK clients.

Runtime configuration is documented in the local execution sections below.
Test-specific tools are described under [Testing tools](#testing-tools).

## Testing tools

| Tool | Role |
| --- | --- |
| JUnit 5 | Defines and runs automated tests through Maven Surefire. |
| Mockito | Replaces collaborating components with controllable mocks, simulates dependency failures and verifies interactions. |
| MockMvc | Exercises Spring MVC request handling in-process and checks response status, headers and content without starting an HTTP server. |
| LocalStack | Emulates Amazon S3 and DynamoDB; the selected-test runner starts a dedicated instance for integration and timing checks. |
| JaCoCo | Collects line and branch execution data for the seven classes defined in the structural coverage plan; enabled only by the ST `coverage` profile. |

JUnit 5, Mockito and MockMvc are supplied through `spring-boot-starter-test`.

The [original baseline](docs/baseline/2026-12-01-java21/RESULTS.md) passed 10 tests.
Additional C/A/D test source is implemented. Non-baseline trial records have been
cleared; formal selected-test reruns are pending, so no current all-pass total is
claimed. A4 uses the no-orphan requirement as its oracle and must fail if an
archive remains. D3 tests the required error response and records residual state
without imposing an unspecified rollback requirement.

Unit tests use mocked HTTP/SDK dependencies; integration tests use actual HTTP
and LocalStack. LocalStack tests require `ST_INTEGRATION_AWS_ENDPOINT`; otherwise
the storage class is skipped. [The host runner](docs/run-cad-integration.ps1)
requires an explicit `TestSelector` and a fresh evidence directory under
`docs/test-results/`. Unit tests can be selected with `mvn -Dtest=ClassName test`.
The runner accepts `-RunMode functional`, `coverage` or `timing`; timing and
coverage must run separately. Timing-tagged tests are excluded from ordinary
runs and selected through the `timing` profile. Coverage reports are generated
even after failing assertions, without hiding the failed test status.

The [response-time plan](docs/Q2-timing-plan.md) defines four HTTP operations,
1/10-parcel inputs and the 100 ms per-response criterion. The
[structural plan](docs/structural-coverage-plan.md) fixes reporting scope and
review criteria. The [Q3 source inspection](docs/Q3-inspection.md) records design
strengths, consistency findings and review limitations. Timing/coverage code is
implemented; numerical results and formal test reruns remain pending.



## Requirements

This catalogue details the project requirements from the ILP CW2 specification
(sections 2–4 and Appendices E–G), together with the quality criteria selected for
the Software Testing portfolio. The specification remains the authoritative source
for the original ILP requirements. The entries below describe expected behaviour;
test execution evidence is needed to establish whether the implementation meets
them.

### Requirements selected for focused testing

<a name="selected-requirements-summary"></a>

**Summary**

- **Calculation:** correct parcel charges and shipment totals, including `UNRATED` handling.
- **Archiving:** preserve and retrieve the original manifest bytes, with clean-up after a failed index write.
- **Deletion:** remove the archived manifest and shipment index, including missing-shipment and storage-failure behaviour.

Measurable attributes concern monetary accuracy, byte-for-byte archive fidelity
and a 100 ms response time. Qualitative requirements concern maintainability
through separation of responsibilities and testability through replaceable
dependencies.

The detailed requirements follow. Their identifiers allow test plans and results
to refer to individual requirements.

**Parcel charge calculation** — ILP sections 2.2 and 3.

| ID | Requirement |
| --- | --- |
| C1 | Obtain tariff data for each parcel through the tariff client and calculate its charge as `(baseFee + pricePerKg × weightKg) × (1 + fuelSurchargeRate)`. Use decimal arithmetic and round each parcel charge `HALF_UP` to two decimal places before summation. |
| C2 | Set `totalCharge` to the sum of the rounded charges of all `RATED` parcels. `parcelCount` must include every parcel, whether rated or unrated. The registration response must include individual parcel results; the stored shipment summary must retain the total charge and parcel count. |
| C3 | An unknown tariff, HTTP error or timeout must leave the affected parcel `UNRATED` without aborting registration. Retain its 1-based `parcelNo`, `tariffCode` and `weightKg`; set `serviceName`, `baseFee`, `pricePerKg`, `fuelSurchargeRate` and `charge` to `null`. An unrated parcel contributes nothing to `totalCharge`. |

**Raw-manifest archiving and retrieval** — ILP sections 2.1, 4.0 and 4.1.

| ID | Requirement |
| --- | --- |
| A1 | Archive the exact request bytes, preserving whitespace, unknown fields and their values. Do not rebuild the archive by serialising the parsed DTO or add calculated charges to it. |
| A2 | A successful registration must create one S3 object under `manifests/{carrierId}/{shipmentRef}.json`, with content type `application/json`, and one DynamoDB item whose `manifestKey` points to that object. Archive the raw manifest before pricing and writing the shipment index. |
| A3 | `GET /shipments/{shipmentRef}/manifest` must return the archived bytes unchanged. Return 404 when the shipment or its archived manifest cannot be found. |
| A4 | If the DynamoDB write fails after archiving, remove the newly archived S3 object and return 500, leaving no orphaned archive. Check both stores when evaluating this requirement. |

**Shipment deletion** — ILP section 2.1 and Appendix E; this project selects the
policy that removes both the archive and the index rather than retaining the
archive for audit.

| ID | Requirement |
| --- | --- |
| D1 | Deleting an existing shipment must remove its S3 archive and corresponding DynamoDB item, and return 204 with no response body. Subsequent summary and manifest requests must return 404, and carrier listings must no longer contain the shipment. |
| D2 | Deleting an unknown shipment reference must return 404 with `SHIPMENT_NOT_FOUND` and must not remove unrelated data. |
| D3 | Unexpected deletion failures must return 500 with `INTERNAL_ERROR` rather than report success. Examine the remaining archive and index state for failures at each storage operation. |

The current deletion implementation removes the S3 object before the DynamoDB
item. If the second operation fails, an index entry may remain after its archive
has been deleted. Registration clean-up is also compensating behaviour rather
than a transaction across both stores. These are limitations to investigate, not
claims that all failure cases satisfy the requirements.

**Quality requirements for these areas**

| ID | Attribute | Criterion and source |
| --- | --- | --- |
| Q1 | Monetary accuracy and archive fidelity | Compare charges with independently derived expected values and retrieved manifests with the original bytes. These refine C1–C2 and A1–A3. |
| Q2 | Response time | Assess HTTP responses against a 100 ms limit under the conditions recorded in the ST timing test plan. This requirement is selected for the ST portfolio; it is not a response-time limit stated in the ILP specification. The plan must define the endpoints, input sizes, load, warm-up and measurement boundaries. |
| Q3 | Maintainability and testability | Keep calculation, orchestration and external access responsibilities separate, and allow tariff and storage dependencies to be replaced so components can be tested in isolation. Assess these qualitative criteria through inspection and isolated tests, drawing on ILP sections 3.2 and 4.3. |

### Other project requirements

The following requirements provide the broader project context. They are not
selected as separate areas for focused ST evaluation, although some are already
exercised by the existing tests or support the workflows above. This grouping is
not a statement that they have no test coverage.

| ID | Area | Requirement summary | ILP source |
| --- | --- | --- | --- |
| O1 | Input validation | Reject unreadable JSON and invalid manifests with 400 before writing to either store. Require a non-blank `manifestNo`, a carrier with a non-blank `carrierId` and valid contact email, a valid dispatch date, a non-empty parcel list, non-blank tariff codes and positive weights. Identifiers use canonical UUID strings and dates use ISO format. | Sections 2.1–2.2; Appendix E |
| O2 | Duplicate prevention | Check `manifestNo` through `manifest-index` before archiving. Reject an already registered manifest with 409 and `DUPLICATE_MANIFEST`, without creating another archive or shipment item. | Sections 3.3 and 4.0 |
| O3 | Registration metadata and response | Generate a new `shipmentRef` UUID, record the registration time and `REGISTERED` state, and return 201 with the specified `ShipmentRecord` shape. | Sections 2.2 and 3.3 |
| O4 | Summary queries | Return a shipment summary by reference, or 404 for an unknown shipment. Summaries contain the indexed metadata, parcel count, total charge and archive key, without the per-parcel results returned at registration. | Sections 2.1–2.2 and 4.2 |
| O5 | Carrier listings | Return all shipments belonging to the requested carrier, ordered by `dispatchDate` from oldest to newest. Use `carrier-dispatch-index` and follow all DynamoDB result pages. | Sections 2.1 and 4.2; Appendix D |
| O6 | Error reporting and logging | Return the specified `ProblemReport` structure and status/error codes. Log registrations, unpriced parcels, failed-write clean-up and deletions with shipment or manifest context; never log secrets or full environment dumps. | Section 2.2; Appendix E |
| O7 | Architecture and external access | Keep controllers, services, clients, mappers and repositories in their specified roles. Controllers must not call the tariff service or AWS SDK directly; AWS SDK access belongs behind repository interfaces. Map external tariff DTOs into an internal model and configure the tariff URL, timeouts and implementation selection. | Sections 1, 3.2 and 4.3 |
| O8 | Storage access and configuration | Use S3 for raw manifests and DynamoDB for the shipment index. Read endpoint, region, bucket, table and credentials from configuration; use `GetItem`/`Query` for lookups rather than `Scan`. The surrounding environment creates storage resources, not application code. | Sections 4–4.3; Appendix A |
| O9 | Health, API access and container execution | Expose `/actuator/health` with status `UP`, honour `SERVER_PORT`, accept requests without an authorisation header, and run the service as one container that reaches its externally supplied dependencies through configuration. | Sections 2.1 and 5; Appendices A and G |
| O10 | Original testing and delivery obligations | Supply charge/rounding, mapper, mocked service, mocked HTTP tariff client, MockMvc controller, repository and integration-style tests, including the pricing-failure path. Automated tests must not call the real external tariff service. Deliver the runnable image and rebuildable source, and complete the specified local dry run. | Section 5; Appendices F–G |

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

```bash
docker build -t ilp:cw2 .
docker save ilp:cw2 -o ilp_submission_image.tar
```

The Dockerfile builds with `-DskipTests`; building an image does not demonstrate
that automated tests passed. Run the tests separately.

The supplied `check_submission.sh` checks image loading, startup and health.
`dry_run.sh` rebuilds and reloads the image, starts the dependencies, checks health,
registers a manifest and lists carrier shipments. These selected smoke checks do
not cover the full specification or all failure cases. On Windows, run them using
Git Bash or WSL with Docker, Java/Maven and `curl` available:

```bash
bash check_submission.sh ilp_submission_image.tar
bash dry_run.sh
bash dry_run.sh --keep
bash dry_run.sh --timeout 180
```

The dry run removes/recreates its test container and normally tears down the
associated Compose stack. It may stop a development stack using this project.
`--keep` leaves the environment running; follow the script's printed cleanup
instructions afterwards. A passing smoke check is not a complete correctness claim.

The ILP CW2 delivery consists of the image archive and source/build files, as
specified in the ILP brief. Software Testing has a separate portfolio and
self-assessment submission, supported by the project and its recorded evidence.
