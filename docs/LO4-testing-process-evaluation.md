# LO4 Evaluation of the Testing Process

Here I look at what the Calculation and Archiving tests cover, what they miss,
and what I would change next. The detailed results and their analysis are in
[LO3](LO3-testing-results-and-evaluations.md).

## 1. Gaps and Omissions

### 1.1 What Was Identified in Earlier Evaluations

As discussed in [LO2](LO2-test-plan.md#31-evaluation-of-the-testing-plan) and
[LO3](LO3-testing-results-and-evaluations.md#32-passed-tests), some wider
registration and query behaviours are omitted from the focused testing or
checked only with fixed inputs. The tests do not establish the correctness of
the complete processes or the behaviour of production services. The timing
samples cover fixed 1- or 10-parcel inputs at concurrency 1.

R-A5 still lacks a dedicated real-HTTP 404 check. Functional partition and
boundary coverage have not been quantified, and an independent review of the
test assumptions has not been documented.

### 1.2 Further Observations about the Process

The production code was kept fixed, so I did not assess regression after functional changes. Acceptance testing
was not carried out with representative users, so I cannot say that the selected
functions and targets meet their actual needs.

What I have not evaluated is whether these workloads represent real use. I do
not have an operational profile showing how often the operations and input sizes
occur. The wider operational envelope and capacity limit have not been established
either.

I have not systematically evaluated how well the chosen test suites and assertions
detect faults, nor have I tried to improve them based on the systematic evaluation. 

I planned thirty measurements per workload, but not repeated complete timing
runs. So the plan does not assess variation between runs under the same conditions.

## 2. Target Levels and Their Justification

I use the [adequacy criteria defined in LO3](LO3-testing-results-and-evaluations.md#2-evaluation-criteria-for-testing-adequacy).
The target levels below apply to the existing evaluated suite.

- **Functional checks: 100% pass.** I expect all 83 cases in the evaluated
  functional suite to pass: 65 unit, 8 integration and 10 system cases, including
  parameterised rows and supporting checks. Amounts, original bytes and final
  storage states have exact expected results, so these checks must match the
  selected requirements.

- **Branch execution: 10/10 in-scope outcomes.** I aim to execute all ten identified
  branch outcomes mapped to Calculation and Archiving at least once. There are
  few such decisions, so this is practical. The six supporting outcomes remain
  in the full report, but 16/16 is not required for this focused target.

- **Timing: all measured responses valid and at most 100 ms.** Each workload has
  30 measured responses. POST, summary GET and raw-manifest GET each use 1- and
  10-parcel inputs, giving six workloads and 180 measured responses, with five
  warm-ups per workload. Using one limit makes comparison simple, but this is an
  exploratory local target, not an ILP requirement or one confirmed with users.

For R-Q3, I check separate responsibilities in the [calculation code](../src/main/java/de/campusshop/dispatch/service/ChargeCalculator.java#L16-L20)
and replaceable dependencies in the [service constructor](../src/main/java/de/campusshop/dispatch/service/ShipmentRegistrationService.java#L46-L54).

## 3. Comparison with the Targets

- **Functional checks: 82/83 pass, against a target of 83/83.** Unit cases are
  65/65, integration cases 8/8 and system cases 9/10.
  R-A6 fails when both index writing and cleanup fail: the response is 500, but
  an S3 archive remains. So the required final storage state is not met. The
  detailed analysis is in [LO3](LO3-testing-results-and-evaluations.md#31-failed-tests).

- **Branch execution: 10/10, meeting the reviewed target.** All ten outcomes
  mapped to Calculation and Archiving are executed. Supporting outcomes are 3/6,
  giving 13/16 (81.25%) in the full report.
  The focused target does not require 16/16 because those six supporting outcomes
  are outside the selected functional scope. They remain counted in the report,
  as explained in the [LO3 branch review](LO3-testing-results-and-evaluations.md#33-structural-coverage).
  But meeting the 10/10 branch execution target does not satisfy the combined
  adequacy criterion while R-A6 still fails.

- **Timing: 5/6 workloads pass, against a target of 6/6.** Each passing workload
  has 30/30 valid measured responses within 100 ms.
  Ten-parcel registration has 0/30 measured responses within the limit, although
  30/30 are functionally valid. The cause of the delay has not been isolated, so
  I cannot yet identify which part needs improvement. The evidence and analysis
  are in [LO3](LO3-testing-results-and-evaluations.md#31-failed-tests).

For R-Q3, inspection of the [calculation code](../src/main/java/de/campusshop/dispatch/service/ChargeCalculator.java#L16-L20) and [service constructor](../src/main/java/de/campusshop/dispatch/service/ShipmentRegistrationService.java#L46-L54),
together with isolated tests, supports separate responsibilities and replaceable dependencies.

## 4. What Would I Do to Meet the Targets?

I separate work towards the current targets from changes that would strengthen
our testing beyond the present suite.

### 4.1 Meeting the Current Targets

#### Failed Registration Clean-up

I would review the cleanup in `ShipmentRegistrationService.register` and
`S3ManifestArchive.remove`, considering retries for temporary failures and
recovery for unfinished cleanup. Any design needs checking against R-A6:
eventual deletion alone would not meet the current no-orphan state after a
failed request, and persistent storage failure may prevent immediate removal.
I would rerun the retained R-A6 case and the functional suite using the same
oracle to assess progress from 82/83 towards 83/83.

#### Response Time

For the 6/6 timing target, I would add phase timings around tariff requests,
calculation and storage access to identify the bottleneck before choosing
implementation changes. After a change, I would rerun the six original workloads
against 100 ms, with the extra diagnostic instrumentation disabled for the final
measurements. I would also repeat complete runs under recorded conditions to
assess variation, keeping all results.

### 4.2 Strengthening the Testing Beyond the Current Targets

#### Coverage Testing

Testing more complete registration and retrieval use cases, including validation,
duplicate handling and error paths, could expose gaps left by testing selected
fragments. Mapping these scenarios back to requirements and reviewing shared
decisions within methods would also help identify omissions in the manual
branch classification.

#### HTTP Error Responses

The missing R-A5 HTTP check would exercise `ShipmentController`, the not-found
paths in `ShipmentQueryService`, and the 404 mapping in `ProblemReportAdvice.notFound`.
Unit tests already check `ShipmentNotFoundException`; this would check the
response through the complete request path. It is a specification-based test
obligation from Chapter 9 and a system verification check from Chapter 22, not
diagnostic output.

#### Operational Profile

Beyond the issues evaluated in [LO3](LO3-testing-results-and-evaluations.md#31-failed-tests),
I could try a pre-release version with representative users in a controlled alpha
test. Usage records and feedback could help build an initial operational profile
and improve timing workloads and targets. The profile would still need checking,
since controlled use may differ from production.

#### Mutation Testing

To address the lack of a systematic assessment of fault-detection ability,
I could use mutation testing.
I would start with the passing `ChargeCalculator` tests, introduce small code
changes and check whether the tests kill the mutants. Using a passing baseline
keeps an existing failure from being mistaken for detecting a mutation. If a
mutant survives, I would check whether it is equivalent to the original or
whether a case or assertion is missing. This could guide useful additions to
the suite, instead of just increasing its size. It would not establish
production reliability.

## Supporting Documents and Evidence

- [Selected requirements and numbering](LO1-selected-requirements.md)
- [LO2 Test Plan](LO2-test-plan.md)
- [LO3 results, analysis and limitations](LO3-testing-results-and-evaluations.md)
- [Functional and coverage run](test-results/2026-12-02-ca-functional-01/RESULTS.md)
- [Timing run and samples](test-results/2026-12-02-ca-timing-01/RESULTS.md)
- [Timing conditions and sampling](timing-test-plan.md)
- [Structural coverage scope](LO3-testing-results-and-evaluations.md#33-structural-coverage)
- [Service dependencies](../src/main/java/de/campusshop/dispatch/service/ShipmentRegistrationService.java#L46-L54)

Saved test source labels and reports keep their original numbering; their A4
corresponds to the current R-A6.
