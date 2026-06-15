#!/bin/sh
set -e

JAVA_OPTS="${JAVA_OPTS:-}"

if [ -n "${NEW_RELIC_LICENSE_KEY}" ]; then
  export NEW_RELIC_APP_NAME="${NEW_RELIC_APP_NAME:-QuickRide API}"
  export NEW_RELIC_ENVIRONMENT="${NEW_RELIC_ENVIRONMENT:-development}"
  JAVA_OPTS="$JAVA_OPTS -javaagent:/app/newrelic/newrelic.jar"
  JAVA_OPTS="$JAVA_OPTS -Dnewrelic.config.file=/app/newrelic/newrelic.yml"
  echo "New Relic APM enabled (app=${NEW_RELIC_APP_NAME}, env=${NEW_RELIC_ENVIRONMENT})"
else
  echo "NEW_RELIC_LICENSE_KEY not set — running without New Relic agent"
fi

exec java $JAVA_OPTS -jar /app/app.jar
