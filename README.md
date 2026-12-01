# CampusShop DataHub: Dispatch Manifest Hub

A Java 21 / Spring Boot REST service developed for Informatics Large Practical (ILP)
Coursework 2 and used as the system under test for the Software Testing portfolio.
It registers parcel shipment manifests, retrieves tariffs from an external HTTP
service, archives original request bytes in S3 and stores shipment summaries in
DynamoDB. LocalStack provides the local S3 and DynamoDB environment.

This project is based on the supplied ILP CW2 starter. The application and existing
tests are implemented, although some source comments retain starter `TODO` wording.
The coursework specification defines the expected behaviour. Further ST tests and
evaluations should be accompanied by their own execution evidence.

## Behaviour and structure

The registration flow checks for duplicates, archives the raw manifest, prices each
parcel and writes the shipment index. Charges use `BigDecimal` and are rounded
`HALF_UP` to two decimal places per parcel before summation. Unknown or unavailable
tariffs produce `UNRATED` parcels: they remain in the parcel count but do not add to
the total charge. If the index write throws, registration attempts to remove the
archived object. This compensation is not a transaction across both stores.

The deletion policy removes the archive first, then the shipment index, returning
204 on success. Unknown shipments return 404. Failure between the two operations
may leave partial state and should be considered when evaluating the tests.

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

The existing suite contains 10 active test methods in three classes: simulated
tariff lookup, registration with mocked dependencies, and MockMvc API checks using
in-memory stores and simulated tariffs. It includes success, UNRATED, duplicate,
cleanup, health, workflow and invalid-input checks. These tests do not establish
the behaviour of the real HTTP tariff or S3/DynamoDB adapters. The count describes
the source suite, not a claim that a fresh run has passed. Execution reports are
written to `target/surefire-reports/`.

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
tariff service and 4566 for LocalStack. The Compose initialization step creates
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
