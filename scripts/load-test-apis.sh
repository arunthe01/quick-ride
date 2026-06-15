#!/usr/bin/env bash
# Generate API load for New Relic APM dashboards.
# Usage: ./scripts/load-test-apis.sh [base_url] [duration_seconds] [concurrency]
#
# Prerequisites: curl, jq, running QuickRide API (docker compose up)

set -euo pipefail

BASE_URL="${1:-http://localhost:8080}"
DURATION="${2:-120}"
CONCURRENCY="${3:-10}"

echo "Load test: ${BASE_URL} for ${DURATION}s with concurrency ${CONCURRENCY}"

TOKEN="$(
  curl -sf "${BASE_URL}/v1/auth/rider/login" \
    -H "Content-Type: application/json" \
    -d '{"email":"alice@quickride.com","password":"demo123"}' \
    | jq -r '.accessToken'
)"

if [ -z "$TOKEN" ] || [ "$TOKEN" = "null" ]; then
  echo "Failed to obtain rider JWT — is the API running?" >&2
  exit 1
fi

RIDER_ID="11111111-1111-1111-1111-111111111111"
AUTH_HEADER="Authorization: Bearer ${TOKEN}"
END=$((SECONDS + DURATION))

worker() {
  local id=$1
  while [ "$SECONDS" -lt "$END" ]; do
    case $((id % 4)) in
      0)
        curl -sf -o /dev/null -w "" \
          -H "$AUTH_HEADER" \
          "${BASE_URL}/v1/matching/nearby?region=us-east-1&lat=40.7128&lng=-74.0060" \
          || true
        ;;
      1)
        curl -sf -o /dev/null -w "" \
          -H "$AUTH_HEADER" \
          -H "Idempotency-Key: load-$(uuidgen 2>/dev/null || echo "$RANDOM-$SECONDS")" \
          -H "Content-Type: application/json" \
          -X POST "${BASE_URL}/v1/rides" \
          -d "{\"riderId\":\"${RIDER_ID}\",\"pickupLat\":40.7128,\"pickupLng\":-74.006,\"destLat\":40.758,\"destLng\":-73.9855,\"tier\":\"STANDARD\",\"paymentMethod\":\"CARD\"}" \
          || true
        ;;
      2)
        curl -sf -o /dev/null -w "" \
          -H "$AUTH_HEADER" \
          "${BASE_URL}/v1/payments/config" \
          || true
        ;;
      3)
        curl -sf -o /dev/null -w "" \
          -H "$AUTH_HEADER" \
          "${BASE_URL}/actuator/health" \
          || true
        ;;
    esac
  done
}

for i in $(seq 1 "$CONCURRENCY"); do
  worker "$i" &
done

wait
echo "Load test complete. View latencies in New Relic → APM → ${NEW_RELIC_APP_NAME:-QuickRide API} → Transactions / Databases."
