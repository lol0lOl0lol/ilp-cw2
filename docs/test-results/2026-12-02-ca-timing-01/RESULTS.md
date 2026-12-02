# C/A system timing results — 2 December 2026

Same tested pom/src hashes as the [functional/coverage run](../2026-12-02-ca-functional-01/RESULTS.md). Timing uses no JaCoCo agent. Java 21, actual local HTTP, controlled HTTP tariffs and LocalStack; the 100 ms target is selected for ST, not required by ILP.

## Outcomes

6 parameterised cases: **5 passed, 1 failed, 0 errors, 0 skipped**. All six workloads completed 5 warm-ups and 30 measured requests: 30 warm-up and 180 measured samples in total. All recorded functional outcomes are OK.

| Workload | Samples | Mean ms | p95 ms | Maximum ms | Over 100 ms |
| --- | ---: | ---: | ---: | ---: | ---: |
| manifest-1 | 30 | 12.25 | 14.17 | 15.37 | 0 |
| manifest-10 | 30 | 11.91 | 15.18 | 16.04 | 0 |
| register-1 | 30 | 29.26 | 35.07 | 67.42 | 0 |
| register-10 | 30 | 433.86 | 465.27 | 474.52 | 30 |
| summary-1 | 30 | 12.38 | 18.28 | 20.85 | 0 |
| summary-10 | 30 | 10.74 | 15.70 | 16.06 | 0 |

## Retained failure and interpretation

`registrationResponsesMeetTheLimit(int)[2]` fails: all 30 measured 10-parcel registrations exceed 100 ms. Successful HTTP/charge responses do not satisfy this separate time criterion. The threshold and samples were retained, without retries or outlier deletion.

The cause of the latency has not been isolated. Registration makes one sequential tariff request per parcel, but this observation alone does not measure which layer causes the delay. Do not infer production latency or a specific TCP/SDK cause from this run.

The other five workloads meet the per-sample limit in this controlled run; this does not establish long-run reliability, cold-start performance, capacity or production AWS behaviour. The client/server share a JVM/container and host, with concurrency 1 and small fixed inputs. Five warm-ups and thirty measurements are a practical sampling choice, not proof of steady state or a production workload model.

## Evidence

- [All CSV samples and summaries](timing-results/), including warm-ups and environment conditions.
- [Maven log](maven-test.txt), [Surefire results](surefire-reports/) and recorded source/image identities.
- Maven and runner exit status are 1; no test failure has been suppressed.
