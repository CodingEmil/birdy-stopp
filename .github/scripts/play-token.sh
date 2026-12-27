#!/usr/bin/env bash
# Prints an access token for the Google Play API, made from the service account key in $KEY.
set -euo pipefail
b64() { openssl base64 -A | tr '+/' '-_' | tr -d '='; }
now=$(date +%s)
head=$(printf '{"alg":"RS256","typ":"JWT"}' | b64)
claims=$(jq -cn --arg iss "$(jq -r .client_email <<< "$KEY")" --argjson now "$now" \
  '{iss: $iss, scope: "https://www.googleapis.com/auth/androidpublisher", aud: "https://oauth2.googleapis.com/token", iat: $now, exp: ($now + 1800)}' | b64)
sig=$(printf '%s.%s' "$head" "$claims" | openssl dgst -sha256 -sign <(jq -r .private_key <<< "$KEY") | b64)
curl -sS --fail-with-body https://oauth2.googleapis.com/token \
  -d grant_type=urn:ietf:params:oauth:grant-type:jwt-bearer -d "assertion=$head.$claims.$sig" | jq -er .access_token
