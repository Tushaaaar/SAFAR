#!/bin/sh
# Usage: sh scripts/smoke-prod.sh api.safar.example.in [amplify-app-domain]
set -eu
API_DOMAIN="$1"
WEB_DOMAIN="${2:-$1}"

for i in $(seq 1 30); do
  curl -fsS "https://$API_DOMAIN/actuator/health" | grep -q '"UP"' && break
  sleep 4
done

curl -fsS "https://$API_DOMAIN/actuator/health" | grep -q '"UP"'
curl -fsSI "https://$WEB_DOMAIN/" | grep -qi 'strict-transport-security'
curl -fsSI "https://$WEB_DOMAIN/" | grep -qi 'content-security-policy'

CODE=$(curl -s -o /dev/null -w '%{http_code}' -X POST "https://$API_DOMAIN/api/auth/login" \
  -H 'Content-Type: application/json' \
  -d '{"username":"police1","password":"Safar@123"}')
[ "$CODE" = "401" ] || { echo "FAIL: demo account reachable in prod (HTTP $CODE)"; exit 1; }

CODE=$(curl -s -o /dev/null -w '%{http_code}' "https://$API_DOMAIN/v3/api-docs")
[ "$CODE" != "200" ] || { echo "FAIL: OpenAPI exposed in prod"; exit 1; }

echo "smoke ok ($API_DOMAIN / $WEB_DOMAIN)"
