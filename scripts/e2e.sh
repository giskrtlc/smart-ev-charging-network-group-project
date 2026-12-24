#!/usr/bin/env bash
# End-to-end scenario against a running stack:
#   station -> reservation -> start/stop charging -> invoice (+ duplicate event check)
# Usage: docker compose up --build -d --wait && ./scripts/e2e.sh
set -euo pipefail

BASE_URL=${BASE_URL:-http://localhost:8080}
RABBIT_URL=${RABBIT_URL:-http://localhost:15672}
ROOT=$(cd "$(dirname "$0")/.." && pwd)

# Reads a value from the environment, then .env, then the compose default.
setting() {
  local value=${!1:-}
  if [[ -z $value && -f $ROOT/.env ]]; then
    value=$(grep -E "^$1=" "$ROOT/.env" | tail -1 | cut -d= -f2- || true)
  fi
  echo "${value:-$2}"
}
RABBIT_USER=$(setting RABBITMQ_USERNAME smartev)
RABBIT_PASS=$(setting RABBITMQ_PASSWORD local-rabbit-password)

command -v jq >/dev/null || { echo "jq is required" >&2; exit 1; }

STATUS=''
BODY=''
TOKEN=''

# request METHOD PATH [JSON]  -> sets STATUS and BODY
request() {
  local args=(-sS -o /tmp/e2e-body.$$ -w '%{http_code}' -X "$1" "$BASE_URL$2")
  [[ -n $TOKEN ]] && args+=(-H "Authorization: Bearer $TOKEN")
  [[ $# -ge 3 ]] && args+=(-H 'Content-Type: application/json' -d "$3")
  STATUS=$(curl "${args[@]}")
  BODY=$(cat /tmp/e2e-body.$$)
}
trap 'rm -f /tmp/e2e-body.$$' EXIT

fail() { echo "FAIL: $1 (status $STATUS) $BODY" >&2; exit 1; }
expect() { [[ $STATUS == "$1" ]] || fail "$2 - expected $1"; echo "  ok  $2 [$1]"; }

# eventually "description" command...  (retries for up to 30 s)
eventually() {
  local what=$1; shift
  for _ in $(seq 1 30); do
    if "$@"; then echo "  ok  $what"; return 0; fi
    sleep 1
  done
  fail "$what"
}

# window FROM_SECONDS LENGTH_SECONDS -> JSON fields for a reservation window relative to now
window() {
  jq -cn --argjson from "$1" --argjson len "$2" \
    '{startTime: ((now|floor) + $from | todate), endTime: ((now|floor) + $from + $len | todate)}'
}

register() {
  request POST /api/auth/register \
    "{\"email\":\"e2e-$1-$(date +%s)-$RANDOM@example.com\",\"password\":\"e2e-password-123\",\"fullName\":\"E2E $1\"}"
  expect 201 "register user $1"
  TOKEN=$(jq -r .accessToken <<<"$BODY")
}

echo "== Gateway: $BASE_URL"
eventually "gateway is healthy" curl -sf -o /dev/null "$BASE_URL/actuator/health"

echo "== Authentication"
request GET /api/reservations
expect 401 "protected endpoint without token"
request POST /api/auth/register '{"email":"bad","password":"1","fullName":""}'
expect 400 "invalid registration input"
register alice
ALICE=$TOKEN

echo "== Station selection"
request GET '/api/stations?availableOnly=true'
expect 200 "list available stations"
POINTS=$(jq -r '.[].points[] | select(.status == "AVAILABLE") | .id' <<<"$BODY")
[[ -n $POINTS ]] || fail "no available charging point"

echo "== Reservation"
POINT=''
for candidate in $POINTS; do
  payload=$(window 30 3600 | jq -c --argjson p "$candidate" '. + {chargingPointId: $p}')
  request POST /api/reservations "$payload"
  if [[ $STATUS == 201 ]]; then POINT=$candidate; break; fi
  [[ $STATUS == 409 ]] || fail "create reservation"
done
[[ -n $POINT ]] || fail "every available point is already booked"
RESERVATION=$(jq -r .id <<<"$BODY")
echo "  ok  reservation $RESERVATION on point $POINT [201]"
request POST /api/reservations "$payload"
expect 200 "identical request is idempotent"

register bob
request POST /api/reservations "$(window 600 1800 | jq -c --argjson p "$POINT" '. + {chargingPointId: $p}')"
expect 409 "overlapping reservation by another user"
request GET "/api/reservations/$RESERVATION"
expect 404 "another user cannot see the reservation"

request POST /api/reservations "$(window 90000 1800 | jq -c --argjson p "$POINT" '. + {chargingPointId: $p, autoConfirm: false}')"
if [[ $STATUS == 201 ]]; then
  OTHER=$(jq -r .id <<<"$BODY")
  request POST "/api/reservations/$OTHER/cancel"
  expect 200 "cancel a pending reservation"
fi

echo "== Charging"
TOKEN=$ALICE
request POST /api/sessions "{\"reservationId\":\"$RESERVATION\"}"
expect 201 "start charging"
SESSION=$(jq -r .id <<<"$BODY")
request POST /api/sessions "{\"reservationId\":\"$RESERVATION\"}"
expect 200 "starting again returns the same session"
request POST "/api/reservations/$RESERVATION/cancel"
expect 409 "cannot cancel while charging"

point_status_is() { request GET "/api/stations/points/$POINT"; [[ $(jq -r .status <<<"$BODY") == "$1" ]]; }
eventually "charging point becomes OCCUPIED" point_status_is OCCUPIED

sleep 3
request POST "/api/sessions/$SESSION/stop"
expect 200 "stop charging"
ENERGY=$(jq -r .energyKwh <<<"$BODY")
jq -e '.status == "COMPLETED" and .energyKwh > 0 and .durationSeconds > 0' <<<"$BODY" >/dev/null \
  || fail "session totals"
EVENT=$(jq -c '{sessionId: .id, reservationId, chargingPointId, stationName, startedAt, stoppedAt,
  durationSeconds, energyKwh, pricePerKwh, currency}' <<<"$BODY")
request POST "/api/sessions/$SESSION/stop"
expect 200 "stopping again is idempotent"

echo "== Billing"
invoice_exists() { request GET "/api/invoices/session/$SESSION"; [[ $STATUS == 200 ]]; }
eventually "invoice created from ChargingSessionCompleted event" invoice_exists
jq -e '.status == "PAID" and ((.amount - (.energyKwh * .pricePerKwh)) | fabs) <= 0.0051' <<<"$BODY" >/dev/null \
  || fail "invoice amount"
AMOUNT=$(jq -r .amount <<<"$BODY")
echo "  ok  $ENERGY kWh -> $AMOUNT $(jq -r .currency <<<"$BODY")"

reservation_completed() { request GET "/api/reservations/$RESERVATION"; [[ $(jq -r .status <<<"$BODY") == COMPLETED ]]; }
eventually "reservation becomes COMPLETED" reservation_completed
eventually "charging point becomes AVAILABLE again" point_status_is AVAILABLE

echo "== Duplicate event (idempotent consumer)"
request GET /api/auth/me
USER_ID=$(jq -r .id <<<"$BODY")
DUPLICATE=$(jq -c --arg u "$USER_ID" '. + {userId: $u}' <<<"$EVENT")
publish=$(jq -cn --arg p "$DUPLICATE" \
  '{properties: {type: "charging.session.completed"}, routing_key: "charging.session.completed",
    payload: $p, payload_encoding: "string"}')
if curl -sf -u "$RABBIT_USER:$RABBIT_PASS" -H 'Content-Type: application/json' \
    -d "$publish" "$RABBIT_URL/api/exchanges/%2F/ev.charging/publish" | jq -e .routed >/dev/null; then
  sleep 3
  request GET /api/invoices
  jq -e --arg s "$SESSION" '[.[] | select(.sessionId == $s)] | length == 1' <<<"$BODY" >/dev/null \
    || fail "duplicate event created a second invoice"
  echo "  ok  redelivered event did not create a second invoice"
else
  fail "could not publish to RabbitMQ management API at $RABBIT_URL"
fi

echo
echo "E2E scenario PASSED"
