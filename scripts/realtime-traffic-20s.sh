#!/usr/bin/env bash
set -euo pipefail

BASE_URL="${BASE_URL:-http://localhost:8081}"
START_TIME=$(date +%s)

log() {
  printf "[%s] %s\n" "$(date '+%H:%M:%S')" "$1"
}

log "Starting 20-second CDC traffic simulation against ${BASE_URL}"

EMAIL_1="rohan.$(date +%s)@example.com"
EMAIL_2="meera.$(date +%s)@example.com"

RESP_1=$(curl -sS -X POST "${BASE_URL}/api/v1/employees" \
  -H "Content-Type: application/json" \
  -d "{\"fullName\":\"Rohan Sharma\",\"email\":\"${EMAIL_1}\",\"department\":\"Engineering\",\"salary\":85000}")
EMP_ID_1=$(echo "$RESP_1" | sed -n 's/.*"id"[[:space:]]*:[[:space:]]*\([0-9][0-9]*\).*/\1/p')
log "Created employee-1 id=${EMP_ID_1}"

sleep 4

curl -sS -X PATCH "${BASE_URL}/api/v1/employees/${EMP_ID_1}" \
  -H "Content-Type: application/json" \
  -d '{"salary":102500,"department":"Payroll"}' > /dev/null
log "Updated employee-1 salary + department"

sleep 4

RESP_2=$(curl -sS -X POST "${BASE_URL}/api/v1/employees" \
  -H "Content-Type: application/json" \
  -d "{\"fullName\":\"Meera Iyer\",\"email\":\"${EMAIL_2}\",\"department\":\"Operations\",\"salary\":73000}")
EMP_ID_2=$(echo "$RESP_2" | sed -n 's/.*"id"[[:space:]]*:[[:space:]]*\([0-9][0-9]*\).*/\1/p')
log "Created employee-2 id=${EMP_ID_2}"

sleep 4

curl -sS -X PATCH "${BASE_URL}/api/v1/employees/${EMP_ID_2}" \
  -H "Content-Type: application/json" \
  -d '{"department":"Finance","salary":78000}' > /dev/null
log "Updated employee-2 department + salary"

sleep 4

curl -sS -X DELETE "${BASE_URL}/api/v1/employees/${EMP_ID_1}" > /dev/null
log "Deleted employee-1"

ELAPSED=$(( $(date +%s) - START_TIME ))
log "Simulation complete in ~${ELAPSED}s"
log "Now inspect payroll-sync-service logs for highlighted [CDC-CHANGE] and [PAYROLL-ACTION] entries"
