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
mvn -B -ntp -Dtest=ChargeCalculatorTest clean test > /evidence/maven-test.txt 2>&1
test_status=$?
set -e
printf '%s\n' "$test_status" > /evidence/maven-exit-code.txt
if [ -d target/surefire-reports ]; then
  cp -R target/surefire-reports /evidence/surefire-reports
fi
date -u +%Y-%m-%dT%H:%M:%SZ > /evidence/test-finished-utc.txt
exit "$test_status"
