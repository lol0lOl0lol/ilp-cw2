"""Check that the current CI suite actually ran; do not suppress test failures."""

import argparse
from collections import Counter
import json
import os
from pathlib import Path
import sys
import xml.etree.ElementTree as ET


EXPECTED_COUNTS = {
    "coverage": {"unit": 65, "integration": 8, "system": 10},
    "timing": {"unit": 0, "integration": 0, "system": 6},
}
EXPECTED_CLASSES = {
    "coverage": {
        "ChargeCalculatorTest", "ShipmentRegistrationServiceTest",
        "ShipmentQueryServiceTest", "ManifestMapperTest", "RestTariffClientTest",
        "SimulationTariffClientTest", "DynamoShipmentRepositoryTest",
        "S3ManifestArchiveTest", "ShipmentApiIntegrationTest",
        "TariffHttpIntegrationTest", "ManifestWorkflowSystemTest",
    },
    "timing": {"ShipmentResponseTimeTest"},
}


def audit_results(evidence_dir, mode):
    evidence_dir = Path(evidence_dir)
    counts = Counter()
    classes = set()
    outcomes = Counter()
    problems = []
    reports = sorted((evidence_dir / "surefire-reports").glob("TEST-*.xml"))
    for report in reports:
        try:
            root = ET.parse(report).getroot()
        except ET.ParseError as error:
            problems.append(f"Cannot parse {report.name}: {error}")
            continue
        for case in root.findall("testcase"):
            classname = case.get("classname", "")
            level = next((name for name in ("unit", "integration", "system")
                          if f".{name}." in classname), "unknown")
            counts[level] += 1
            classes.add(classname.split("$")[0].rsplit(".", 1)[-1])
            outcome = next((name for name in ("skipped", "error", "failure")
                            if case.find(name) is not None), "passed")
            outcomes[outcome] += 1
    for level, expected in EXPECTED_COUNTS[mode].items():
        if counts[level] != expected:
            problems.append(f"{level}: expected {expected} cases, found {counts[level]}")
    if counts["unknown"]:
        problems.append(f"Found {counts['unknown']} cases outside recognised test packages")
    if classes != EXPECTED_CLASSES[mode]:
        problems.append("Missing or unexpected classes: " + ", ".join(
            sorted(classes ^ EXPECTED_CLASSES[mode])))
    if outcomes["skipped"]:
        problems.append(f"{outcomes['skipped']} selected cases were skipped")
    if outcomes["error"]:
        problems.append(f"{outcomes['error']} cases ended in errors rather than assertions")
    exit_file = evidence_dir / "maven-exit-code.txt"
    maven_exit = exit_file.read_text(encoding="utf-8-sig").strip() if exit_file.exists() else None
    if maven_exit is None:
        problems.append("Maven exit code is missing; execution is not verified")
    elif not maven_exit.isdigit():
        problems.append("Maven exit code is invalid")
    elif outcomes["failure"] and maven_exit == "0":
        problems.append("Assertion failures were recorded but Maven reported success")
    coverage = None
    if mode == "coverage":
        coverage_file = evidence_dir / "coverage" / "jacoco.xml"
        try:
            counters = ET.parse(coverage_file).getroot().findall("counter")
            coverage = {counter.get("type"): {
                "covered": int(counter.get("covered", "0")),
                "missed": int(counter.get("missed", "0")),
            } for counter in counters}
            if not coverage:
                problems.append("Coverage report has no counters")
        except (OSError, ET.ParseError, ValueError) as error:
            problems.append(f"Coverage report is missing or invalid: {error}")
    return {
        "mode": mode,
        "expected_cases": EXPECTED_COUNTS[mode],
        "observed_cases": {name: counts[name] for name in EXPECTED_COUNTS[mode]},
        "outcomes": {name: outcomes[name] for name in ("passed", "failure", "error", "skipped")},
        "maven_exit_code": maven_exit,
        "coverage": coverage,
        "execution_verified": not problems,
        "problems": problems,
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--mode", required=True, choices=EXPECTED_COUNTS)
    parser.add_argument("--evidence-dir", required=True, type=Path)
    args = parser.parse_args()
    result = audit_results(args.evidence_dir, args.mode)
    result["github"] = {name: os.environ.get(name) for name in (
        "GITHUB_SHA", "GITHUB_RUN_ID", "GITHUB_RUN_ATTEMPT", "GITHUB_WORKFLOW_REF")}
    args.evidence_dir.mkdir(parents=True, exist_ok=True)
    (args.evidence_dir / "ci-execution-check.json").write_text(
        json.dumps(result, indent=2) + "\n", encoding="utf-8")
    summary = (f"## {args.mode} execution check\n\n"
               f"Cases by level: {result['observed_cases']}\n\n"
               f"Outcomes: {result['outcomes']}\n\n"
               f"Maven exit code: {result['maven_exit_code']}\n\n"
               "Assertion failures remain failures in the test step.\n")
    if result["problems"]:
        summary += "\n" + "\n".join(f"- {problem}" for problem in result["problems"]) + "\n"
    summary_file = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary_file:
        with open(summary_file, "a", encoding="utf-8") as output:
            output.write(summary)
    print(summary)
    return 0 if result["execution_verified"] else 1


if __name__ == "__main__":
    sys.exit(main())
