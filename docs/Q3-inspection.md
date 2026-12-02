# Q3 maintainability and testability inspection

Date: 2 December 2026. Scope: calculation, raw-manifest archiving and deletion.
Method: AI-assisted individual source inspection against the criteria below.
This is not a formal team inspection or independent peer review. The student's
review and interpretation remain necessary.

Findings refer to current source, not new execution. Associated tests were
inspected; formal reruns are pending. No business code was changed.

## Criteria, evidence and findings

| ID | Criterion and source evidence | Finding and implication | Status |
| --- | --- | --- | --- |
| I1 | Separate calculation from HTTP/storage. [`ChargeCalculator.charge`](../src/main/java/de/campusshop/dispatch/service/ChargeCalculator.java) uses `BigDecimal`/`HALF_UP`, without HTTP/AWS access. | The small pure function supports independent monetary fixtures; HTTP/storage changes need not alter calculation. This supports separation, not a claim of complete correctness. | Supported by inspection; C1 rerun pending |
| I2 | Replace external collaborators. [`ShipmentRegistrationService`](../src/main/java/de/campusshop/dispatch/service/ShipmentRegistrationService.java) accepts tariff/archive/repository interfaces, calculator, mapper and `Clock` through its constructor. [`ShipmentQueryService`](../src/main/java/de/campusshop/dispatch/service/ShipmentQueryService.java) accepts repository/archive interfaces. | Mocks or controlled adapters can replace dependencies without business edits. Service test source exercises these seams; integration failure controls delegate to real adapters. Six registration collaborators also create fixture/wiring work and coordinated contracts. | Replaceability visible in source; rerun corroboration pending |
| I3 | Controllers delegate; original bytes remain observable. [`ManifestController`](../src/main/java/de/campusshop/dispatch/controller/ManifestController.java) accepts bytes and delegates parsing/registration. [`ShipmentController`](../src/main/java/de/campusshop/dispatch/controller/ShipmentController.java) delegates query/removal. [`S3ManifestArchive`](../src/main/java/de/campusshop/dispatch/repository/S3ManifestArchive.java) uses `RequestBody.fromBytes`. | Controllers avoid direct tariff/AWS access. Raw bytes give an oracle independent of DTO serialisation. Inspection supports the design but cannot prove byte preservation through the complete workflow. | Supported by inspection; A1–A3 rerun pending |
| I4 | A4 requires no orphan after failed indexing. [`ShipmentRegistrationService.register`](../src/main/java/de/campusshop/dispatch/service/ShipmentRegistrationService.java) attempts removal after `shipments.put` throws, suppresses any cleanup error and rethrows. | If both writes/compensation fail, this method has no retry or durable recovery. Its design cannot guarantee the unconditional no-orphan criterion. The revised integration assertion is expected to expose the residual object; it has not been rerun. | Open A4 finding; preserve failure, no business repair |
| I5 | Deletion failures remain visible. [`ShipmentQueryService.delete`](../src/main/java/de/campusshop/dispatch/service/ShipmentQueryService.java) removes the archive before the index. | Failed index removal can leave a summary without an archive. D3 requires a failure response, not atomic rollback. Record both stores; distinguish response conformance from the operational consistency limitation. Mock calls alone do not prove external state. | Open limitation; D3 response/state rerun pending |
| I6 | Understand exception boundaries. Registration archives before pricing, but cleanup surrounds only the index write. [`RestTariffClient.findTariff`](../src/main/java/de/campusshop/dispatch/client/RestTariffClient.java) catches HTTP `RestClientException` and maps the non-null DTO afterwards. | An unexpected mapping/calculation runtime error could leave the earlier archive. This is a static risk, not a demonstrated failure for valid tariffs or a claim that A4 covers all pricing exceptions. Malformed-but-parseable tariff evaluation needs a justified C/A extension. | Static risk retained; no new tested requirement added |
| I7 | Observe requirements without production edits. Tests compare independent amounts/bytes, capture keys and read both stores; timing uses `nanoTime`; coverage uses an optional agent. | Observations expose results, residual state, time and executed code. Mocks cannot prove persistence; LocalStack cannot prove production AWS behaviour. Coverage overhead requires separate timing runs; timing rejects its agent. | Mechanisms implemented; dynamic evidence pending |

## Assessment and limits

The inspected design supports isolated calculation and replaceable tariff/storage
dependencies, with visible controller/service/adapter responsibilities. This
supports Q3 qualitatively; it is not a numerical maintainability score or proof
that future modifications will be easy.

I4/I5 show why good test seams do not guarantee cross-store consistency. Retain
actual future failures instead of changing expectations to fit the implementation.
I6 remains a source-based risk until a justified scenario is executed.

The same AI assistant helped write the tests and conduct this inspection, so shared
assumptions and missed defects remain possible. Independent amounts, original-byte
oracles and student review help, but do not constitute an independent peer review.
General validation, security, duplicate races and other O areas are not expanded.

After formal runs, link the C1/A1–A4/D1–D3 reports, compare I4/I5 with actual outcomes,
review structural gaps, then select findings for the portfolio. No repairs are made.
