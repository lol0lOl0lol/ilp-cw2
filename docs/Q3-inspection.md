# Q3 maintainability and testability inspection

Date: 2 December 2026. Scope: calculation and raw-manifest archiving.
Method: AI-assisted individual source inspection against the criteria below.
This is not a formal team inspection or independent peer review. The student's
review and interpretation remain necessary.

Findings refer to current source, not new execution. Associated tests were inspected; the [formal functional run](test-results/2026-12-02-ca-functional-01/RESULTS.md) now corroborates isolated test seams and confirms the R-A6 finding. No business code was changed.

Requirement references use the [current numbering](LO1-selected-requirements.md); the original report label A4 maps to R-A6.

## Criteria, evidence and findings

| ID | Criterion and source evidence | Finding and implication | Status |
| --- | --- | --- | --- |
| I1 | Separate calculation from HTTP/storage. [`ChargeCalculator.charge`](../src/main/java/de/campusshop/dispatch/service/ChargeCalculator.java) uses `BigDecimal`/`HALF_UP`, without HTTP/AWS access. | The small pure function supports independent monetary fixtures; HTTP/storage changes need not alter calculation. This supports separation, not a claim of complete correctness. | Supported by inspection and formal C1 execution |
| I2 | Replace external collaborators. [`ShipmentRegistrationService`](../src/main/java/de/campusshop/dispatch/service/ShipmentRegistrationService.java) accepts tariff/archive/repository interfaces, calculator, mapper and `Clock` through its constructor. [`ShipmentQueryService`](../src/main/java/de/campusshop/dispatch/service/ShipmentQueryService.java) accepts repository/archive interfaces. | Mocks or controlled adapters can replace dependencies without business edits. Service test source exercises these seams; system-test failure controls delegate to real adapters. Six registration collaborators also create fixture/wiring work and coordinated contracts. | Corroborated by source and formal isolated checks |
| I3 | Controllers delegate; original bytes remain observable. [`ManifestController`](../src/main/java/de/campusshop/dispatch/controller/ManifestController.java) accepts bytes and delegates parsing/registration. [`ShipmentController`](../src/main/java/de/campusshop/dispatch/controller/ShipmentController.java) delegates query operations. [`S3ManifestArchive`](../src/main/java/de/campusshop/dispatch/repository/S3ManifestArchive.java) uses `RequestBody.fromBytes`. | Controllers avoid direct tariff/AWS access. Raw bytes give an oracle independent of DTO serialisation. Inspection supports the design but cannot prove byte preservation through the complete workflow. | Supported by inspection and formal R-A1/R-A2/R-A5 execution |
| I4 | R-A6 requires no orphan after failed indexing. [`ShipmentRegistrationService.register`](../src/main/java/de/campusshop/dispatch/service/ShipmentRegistrationService.java) attempts removal after `shipments.put` throws, suppresses any cleanup error and rethrows. | If both writes/compensation fail, this method has no retry or durable recovery. Its design cannot guarantee the unconditional no-orphan criterion. The formal system assertion exposed a residual object with an empty index and returned 500. | R-A6 confirmed failing; retained without business repair |
| I6 | Understand exception boundaries. Registration archives before pricing, but cleanup surrounds only the index write. [`RestTariffClient.findTariff`](../src/main/java/de/campusshop/dispatch/client/RestTariffClient.java) catches HTTP `RestClientException` and maps the non-null DTO afterwards. | An unexpected mapping/calculation runtime error could leave the earlier archive. This is a static risk, not a demonstrated failure for valid tariffs or a claim that R-A6 covers all pricing exceptions. Malformed-but-parseable tariff evaluation needs a justified Calculation and Archiving extension. | Static risk retained; no new tested requirement added |
| I7 | Observe requirements without production edits. Tests compare independent amounts/bytes, capture keys and read both stores; timing uses `nanoTime`; coverage uses an optional agent. | Observations expose results, residual state, time and executed code. Mocks cannot prove persistence; LocalStack cannot prove production AWS behaviour. Coverage overhead requires separate timing runs; timing rejects its agent. | Dynamic observations and separate timing/coverage reports saved |

## Assessment and limits

The inspected design supports isolated calculation and replaceable tariff/storage
dependencies, with visible controller/service/adapter responsibilities. This
supports Q3 qualitatively; it is not a numerical maintainability score or proof
that future modifications will be easy.

I4 shows why good test seams do not guarantee cross-store consistency. Retain
the actual R-A6 failure instead of changing expectations to fit the implementation.
I6 remains a source-based risk until a justified scenario is executed.

The same AI assistant helped write the tests and conduct this inspection, so shared
assumptions and missed defects remain possible. Independent amounts, original-byte
oracles and student review help, but do not constitute an independent peer review.
General validation, security, duplicate races and other O areas are not expanded.

The linked report records I4 and the structural gaps. Select these findings for the portfolio without claiming an independent peer review. No repairs are made.
