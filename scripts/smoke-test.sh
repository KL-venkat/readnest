#!/usr/bin/env bash
set -euo pipefail

BASE_URL="${BASE_URL:-http://localhost:8080}"
DEMO_STUDENT_EMAIL="${DEMO_STUDENT_EMAIL:-student@readnest.test}"
: "${DEMO_STUDENT_PASSWORD:?Set DEMO_STUDENT_PASSWORD to the seeded demo student password.}"

curl --silent --show-error --fail "${BASE_URL%/}/actuator/health" |
  jq -e '.status == "UP"' >/dev/null
printf 'Health endpoint: OK\n'

login_payload="$(jq -n \
  --arg email "$DEMO_STUDENT_EMAIL" \
  --arg password "$DEMO_STUDENT_PASSWORD" \
  '{email: $email, password: $password}')"
access_token="$(curl --silent --show-error --fail \
  -H 'Content-Type: application/json' \
  -H 'Accept-Language: en' \
  --data "$login_payload" \
  "${BASE_URL%/}/api/auth/login" | jq -er '.accessToken')"

curl --silent --show-error --fail \
  -H "Authorization: Bearer $access_token" \
  -H 'Accept-Language: en' \
  "${BASE_URL%/}/api/books?lang=en&page=0&size=1" |
  jq -e '.content | length > 0' >/dev/null
printf 'Demo student login and library request: OK\n'
