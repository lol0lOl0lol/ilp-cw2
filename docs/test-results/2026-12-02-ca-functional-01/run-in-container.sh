#!/bin/sh
set -eu
mkdir -p /work/project
cp /source/pom.xml /work/project/
cp -R /source/src /work/project/
cd /work/project
{
  date -u +%Y-%m-%dT%H:%M:%SZ
  java -version
  mvn -version
} > /evidence/java-maven-environment.txt 2>&1
date -u +%Y-%m-%dT%H:%M:%SZ > /evidence/test-started-utc.txt
set +e
case "$ST_RUN_MODE" in
  functional) mvn -B -ntp "-Dtest=$ST_TEST_SELECTOR" clean test > /evidence/maven-test.txt 2>&1 ;;
  coverage) mvn -B -ntp -Pcoverage "-Dtest=$ST_TEST_SELECTOR" clean test > /evidence/maven-test.txt 2>&1 ;;
  timing) mvn -B -ntp -Ptiming "-Dtest=$ST_TEST_SELECTOR" clean test > /evidence/maven-test.txt 2>&1 ;;
  *) printf 'Unknown run mode\n' >&2; exit 2 ;;
esac
test_status=$?
set -e
printf '%s\n' "$test_status" > /evidence/maven-exit-code.txt
if [ "$ST_RUN_MODE" = coverage ]; then
  # Test failures stop Maven's lifecycle. Generate the report in a separate command,
  # retaining both exit codes; never convert a failing test run into success.
  set +e
  mvn -B -ntp -Pcoverage jacoco:report > /evidence/maven-coverage-report.txt 2>&1
  report_status=$?
  set -e
  printf '%s\n' "$report_status" > /evidence/coverage-report-exit-code.txt
  if [ -d target/site/jacoco ]; then cp -R target/site/jacoco /evidence/coverage; fi
  if [ -f target/jacoco.exec ]; then cp target/jacoco.exec /evidence/; fi
  if [ "$test_status" -eq 0 ] && [ "$report_status" -ne 0 ]; then test_status=$report_status; fi
  if [ ! -f target/site/jacoco/jacoco.xml ]; then
    printf 'Coverage XML missing; do not report a coverage percentage.\n' > /evidence/coverage-missing.txt
    if [ "$test_status" -eq 0 ]; then test_status=3; fi
  fi
fi
if [ -d target/surefire-reports ]; then cp -R target/surefire-reports /evidence/surefire-reports; fi
if [ -d target/timing-results ]; then cp -R target/timing-results /evidence/timing-results; fi
date -u +%Y-%m-%dT%H:%M:%SZ > /evidence/test-finished-utc.txt
exit "$test_status"
