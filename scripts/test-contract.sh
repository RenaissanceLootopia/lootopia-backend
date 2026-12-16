#!/usr/bin/env bash
# Vérifie scripts/check-contract.sh sur de petites descriptions OpenAPI. Docker doit tourner.
set -euo pipefail

checker="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/check-contract.sh"
repo=$(mktemp -d)
trap 'rm -rf "$repo"' EXIT
cd "$repo"

git init -q
git config user.name "Test"
git config user.email "test@example.invalid"
git -c commit.gpgsign=false commit -qm "feat: base LOOT-1" --allow-empty
base=$(git rev-parse HEAD)

commit() {
  git -c commit.gpgsign=false commit -qm "$1" --allow-empty
}

# Description de départ : un catalogue (réponse) et une connexion (requête).
spec() {
  local hunt_extra=${1:-} login_required=${2:-'"email"'} extra_path=${3:-} catalog=${4:-true}
  local catalog_path=''
  if [[ $catalog == true ]]; then
    catalog_path='"/api/hunts": {"get": {"responses": {"200": {"description": "ok", "content": {"application/json":
      {"schema": {"type": "array", "items": {"$ref": "#/components/schemas/CatalogHunt"}}}}}}}},'
  fi
  cat <<EOF
{"openapi": "3.1.0", "info": {"title": "API", "version": "v1"},
 "paths": {
   $catalog_path
   $extra_path
   "/api/auth/login": {"post": {"requestBody": {"required": true, "content": {"application/json":
     {"schema": {"\$ref": "#/components/schemas/LoginRequest"}}}},
     "responses": {"200": {"description": "ok"}}}}},
 "components": {"schemas": {
   "CatalogHunt": {"type": "object", "properties": {"id": {"type": "string"}, "title": {"type": "string"}$hunt_extra}},
   "LoginRequest": {"type": "object", "required": [$login_required],
     "properties": {"email": {"type": "string"}, "captcha": {"type": "string"}}}}}}
EOF
}

spec ', "stepCount": {"type": "integer"}' > base.json

check() {
  local title=$1 head_spec=$2
  : > "$repo/summary.md"
  PR_TITLE="$title" BASE_SHA="$base" HEAD_SHA="$(git rev-parse HEAD)" GITHUB_STEP_SUMMARY="$repo/summary.md" \
    bash "$checker" base.json "$head_spec" 2> "$repo/errors.txt"
}

must_pass() {
  if ! check "$1" "$2"; then
    printf 'Échec : contrôle refusé pour « %s » (%s).\n' "$1" "$2" >&2
    cat "$repo/errors.txt" >&2
    exit 1
  fi
}

must_reject() {
  if check "$1" "$2"; then
    printf 'Échec : rupture acceptée sans marque pour « %s » (%s).\n' "$1" "$2" >&2
    exit 1
  fi
  if ! grep -q 'Rupture de contrat non marquée' "$repo/summary.md"; then
    printf 'Résumé inattendu :\n' >&2
    cat "$repo/summary.md" >&2
    exit 1
  fi
}

cp base.json same.json
spec ', "stepCount": {"type": "integer"}, "badge": {"type": "string"}' '"email"' \
  '"/api/me": {"get": {"responses": {"200": {"description": "ok"}}}},' > compatible.json
spec '' > field-removed.json
spec ', "stepCount": {"type": "integer"}' '"email", "captcha"' > required-added.json
spec ', "stepCount": {"type": "integer"}' '"email"' '' false > route-removed.json

# Sans changement ou avec des ajouts compatibles, aucune marque n'est demandée.
must_pass "feat: rien de cassé LOOT-2" same.json
grep -q 'Aucun changement de contrat' summary.md
must_pass "feat: ajouter des champs LOOT-2" compatible.json
grep -q 'Aucune rupture' summary.md
grep -q '/api/me' summary.md

# Les trois ruptures citées par LOOT-370 échouent sans marque.
must_reject "feat: retirer un champ LOOT-2" field-removed.json
must_reject "feat: exiger un captcha LOOT-2" required-added.json
must_reject "feat: retirer le catalogue LOOT-2" route-removed.json

# La même PR passe une fois marquée, par le titre ou par un pied de page.
must_pass "feat(chasse)!: retirer le catalogue LOOT-2" route-removed.json
git -c commit.gpgsign=false commit -q --allow-empty -m "feat: retirer le catalogue LOOT-2" \
  -m "BREAKING CHANGE: le catalogue disparaît."
must_pass "feat: retirer le catalogue LOOT-2" route-removed.json

# Vers develop, un « ! » dans un commit seul ne suffit pas : le squash garde le titre de la PR.
base=$(git rev-parse HEAD)
commit "feat!: retirer le catalogue LOOT-2"
must_reject "feat: retirer le catalogue LOOT-2" route-removed.json
# Vers main, la fusion garde les commits : il suffit.
BASE_REF=main must_pass "chore(release): livrer LOOT-2" route-removed.json

# Branche cible sans description : rien à comparer.
: > summary.md
PR_TITLE="feat: premier export LOOT-2" BASE_SHA="$base" HEAD_SHA="$base" GITHUB_STEP_SUMMARY="$repo/summary.md" \
  bash "$checker" absent.json same.json
grep -q 'rien à comparer' summary.md

echo "Contrôle du contrat : tous les cas passent."
