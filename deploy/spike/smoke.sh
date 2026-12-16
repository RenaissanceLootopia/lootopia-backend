#!/usr/bin/env bash
set -euo pipefail

url="${1:-http://localhost:${SPIKE_PORT:-8088}}"
url="${url%/}"
response=$(mktemp)
trap 'unlink "$response"' EXIT

curl -fsS --max-time 5 --retry 10 --retry-connrefused --retry-delay 1 "$url/" > "$response"
if ! grep -q 'id="root"' "$response"; then
  echo "Le frontend ne renvoie pas la page React." >&2
  exit 1
fi

status=
for ((attempt = 0; attempt < 60; attempt++)); do
  status=$(curl -s --max-time 3 -o /dev/null -w '%{http_code}' "$url/api/me" || true)
  [[ "$status" == 401 ]] && break
  sleep 1
done
if [[ "$status" != 401 ]]; then
  echo "L'API ne répond pas derrière /api/ (HTTP $status)." >&2
  exit 1
fi

printf -v pseudo 'spike%d%04d' "$(date +%s)" "$(( $$ % 10000 ))"
status=$(curl -sS --max-time 15 -o "$response" -w '%{http_code}'   -H 'Content-Type: application/json'   --data "{\"email\":\"$pseudo@example.invalid\",\"pseudo\":\"$pseudo\",\"password\":\"Test-local-seulement-2026\",\"role\":\"JOUEUR\",\"acceptTerms\":true,\"ageConfirmed\":true}"   "$url/api/auth/register")
if [[ "$status" != 201 ]] || ! grep -q "\"pseudo\":\"$pseudo\"" "$response"; then
  echo "L'inscription via le proxy a échoué (HTTP $status)." >&2
  cat "$response" >&2
  exit 1
fi

printf 'Frontend accessible, API joignable et compte de test créé (%s).\n' "$pseudo"
