# Timing Test Plan

This document records timing-test details selected by the student, with AI assistance in their development and organisation.

Defined on 2 December 2026, before execution. Status: [formally executed](test-results/2026-12-02-ca-timing-01/RESULTS.md); five cases passed and one failed.
The 100 ms criterion is selected for ST, not required by the ILP specification.
It is an exploratory local acceptance target; no stakeholder study establishes
that 100 ms is necessary for the real service.

## Workload and oracle

`ShipmentResponseTimeTest` exercises the running application through real HTTP,
with its production services, tariff client and AWS repositories. Tariffs come
from a controlled loopback HTTP listener; S3 and DynamoDB are emulated by
LocalStack. No failure-injection wrappers replace the storage adapters here.

| Operation | Calculation and Archiving relevance | Functional check outside the timer |
| --- | --- | --- |
| POST `/dispatch/manifests` | Calculation and archiving | 201, correct parcel count and independently expected total |
| GET `/shipments/{ref}` | Retrieve the calculated shipment total | 200, correct parcel count and total |
| GET `/shipments/{ref}/manifest` | Raw archive retrieval | 200, original bytes unchanged |

Each operation has two input sizes: 1 and 10 parcels. Every parcel has weight
0.5 kg and tariff `TRF-ROUND` (base 1.23, price/kg 0.01, surcharge 0), so the
independent expected charge is 1.24 and the expected totals are 1.24 and 12.40.
The larger input exercises repeated pricing calls; it is not claimed to represent
a measured production workload. Actual UTF-8 request sizes are recorded in CSV.
Each iteration uses unique manifest/carrier UUIDs; fixtures are removed directly through the SDK outside
the timer. Successful iterations do not accumulate a growing shipment dataset.

For each of the six workloads:

- Execute 5 warm-up requests, then 30 measured requests, sequentially with one
  client and concurrency 1. Requests use HTTP/1.1 and the same reusable client.
- Start `System.nanoTime()` immediately before `HttpClient.send`; stop once the
  full response body is received. Include local HTTP transport, application and
  dependency time; exclude request construction, fixture setup and assertions.
- Retain every warm-up and measured sample, including slow responses. Do not
  retry slow requests, discard outliers or relax the limit after observing data.
- **Pass only if all 30 measured responses are functionally valid and each takes
  at most 100 ms.** A failure during warm-up/setup also fails the test. Transport
  errors abort that workload, preserve partial samples and fail normally.
- Record mean, median, nearest-rank p95, maximum and count exceeding 100 ms.
  These summaries do not replace the per-response acceptance criterion.

The intended complete run has 6 parameterised test cases, 30 warm-up samples and
180 measured samples. Fixture/verification/cleanup requests are additional and
are not counted as timing samples. These counts describe sampling, not a suite cap.

## Execution and evidence

From the project root in PowerShell, select a fresh result directory:

```powershell
.\docs\run-cad-integration.ps1 -RunMode timing -TestSelector ShipmentResponseTimeTest -EvidenceDirectory "$PWD\docs\test-results\q2-timing-01"
```

The runner records selected source hashes, Java/Maven/Docker/image identities and
timestamps. `timing-results/conditions.json` adds JVM arguments, CPU count, heap,
dependency endpoint and sampling settings. Each workload writes CSV and a JSON
summary, including a flag for incomplete measurement. Maven/Surefire retain the
actual failure. The script copies available samples even after a failing test.

The `timing` profile selects the timing tag; ordinary and coverage runs exclude
it. The timing test rejects a JaCoCo agent if both profiles are enabled by mistake.
Do not run another workload or coverage collection concurrently with timing.

## Interpretation and remaining limitations

- The client and server share a JVM/container and host resources. This is a
  system HTTP measurement in a controlled local environment, not an independent
  remote-client or production deployment benchmark.
- LocalStack, fast tariff fixtures, fixed small data and concurrency 1 do not
  represent AWS latency, real tariff service variation, sustained load or capacity.
  The controlled tariff service is deliberately used instead of the live external
  service, in line with the original testing restriction.
- Five warm-up requests are a fixed practical budget, not proof of JVM steady
  state. Thirty samples allow a small descriptive comparison, not an availability
  or long-run reliability claim. Cold start and failure-path timing are excluded.
- JVM scheduling, garbage collection and shared host load can affect samples.
  Record interference if observed; do not infer its cause from one slow sample.
- If the limit fails, retain and analyse that result. Do not modify the business
  implementation or redefine the threshold to make the suite pass.
