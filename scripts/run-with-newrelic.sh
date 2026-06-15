#!/usr/bin/env bash
# Run Spring Boot locally with the New Relic Java agent (optional local APM).
# Usage: export NEW_RELIC_LICENSE_KEY=... && ./scripts/run-with-newrelic.sh

set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
AGENT_DIR="${ROOT}/backend/.newrelic-agent"
AGENT_VERSION="${NEW_RELIC_AGENT_VERSION:-8.18.0}"
AGENT_JAR="${AGENT_DIR}/newrelic.jar"
CONFIG="${ROOT}/backend/newrelic/newrelic.yml"

if [ -z "${NEW_RELIC_LICENSE_KEY:-}" ]; then
  echo "Set NEW_RELIC_LICENSE_KEY before running." >&2
  exit 1
fi

mkdir -p "$AGENT_DIR"
if [ ! -f "$AGENT_JAR" ]; then
  echo "Downloading New Relic Java agent ${AGENT_VERSION}..."
  curl -fsSL \
    "https://download.newrelic.com/newrelic/java-agent/newrelic-agent/${AGENT_VERSION}/newrelic-java-${AGENT_VERSION}.zip" \
    -o /tmp/newrelic.zip
  unzip -qo /tmp/newrelic.zip -d /tmp/newrelic-extract
  cp /tmp/newrelic-extract/newrelic/newrelic.jar "$AGENT_JAR"
  rm -rf /tmp/newrelic.zip /tmp/newrelic-extract
fi

export NEW_RELIC_APP_NAME="${NEW_RELIC_APP_NAME:-QuickRide API (Local)}"
export NEW_RELIC_ENVIRONMENT="${NEW_RELIC_ENVIRONMENT:-development}"

cd "${ROOT}/backend"
exec mvn -q spring-boot:run \
  -Dspring-boot.run.jvmArguments="-javaagent:${AGENT_JAR} -Dnewrelic.config.file=${CONFIG}"
