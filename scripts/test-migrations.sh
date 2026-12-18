#!/usr/bin/env bash
# Vérifie scripts/check-migrations.sh dans un dépôt git jetable.
set -euo pipefail

checker="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/check-migrations.sh"
repo=$(mktemp -d)
out=$(mktemp -d)
trap 'rm -rf "$repo" "$out"' EXIT
cd "$repo"
unset GITHUB_ACTIONS

git init -q -b develop
git config user.name "Test"
git config user.email "test@example.invalid"
git config core.autocrlf false
dir=src/main/resources/db/migration
mkdir -p "$dir"

commit() {
  git add -A
  git -c commit.gpgsign=false commit -qm "$1" --allow-empty
}

check() {
  bash "$checker" "$@" 2> "$out/errors.txt"
}

must_pass() {
  if ! check "$@"; then
    printf 'Échec : contrôle refusé à tort (%s).\n' "$*" >&2
    cat "$out/errors.txt" >&2
    exit 1
  fi
}

# Le contrôle doit échouer et son message contenir le texte attendu.
must_reject() {
  local expected=$1
  shift
  if check "$@"; then
    printf 'Échec : contrôle accepté à tort (%s).\n' "$*" >&2
    exit 1
  fi
  if ! grep -q -- "$expected" "$out/errors.txt"; then
    printf 'Message inattendu pour %s :\n' "$*" >&2
    cat "$out/errors.txt" >&2
    exit 1
  fi
}

echo "create table users (id uuid);" > "$dir/V1__create_users.sql"
echo "create table hunt (id uuid);" > "$dir/V2__create_hunt.sql"
echo "-- documentation" > "$dir/README.md"
commit "feat: base LOOT-1"
base=$(git rev-parse HEAD)

# Ajouter une migration passe, et toucher à un fichier qui n'est pas une V*.sql aussi.
git checkout -q -b ajout
echo "create table hunt_step (id uuid);" > "$dir/V3__create_hunt_step.sql"
echo "-- autre documentation" > "$dir/README.md"
commit "feat: ajouter une migration LOOT-2"
must_pass changes "$base"
must_pass duplicates

# Modifier, supprimer ou renommer une migration fusionnée échoue en nommant le fichier.
git checkout -q -b modification "$base"
echo "create table users (id uuid, pseudo text);" > "$dir/V1__create_users.sql"
commit "fix: modifier V1 LOOT-2"
must_reject "V1__create_users.sql est déjà fusionnée : ne la modifiez pas. Écrivez une nouvelle migration" changes "$base"

git checkout -q -b suppression "$base"
git rm -q "$dir/V2__create_hunt.sql"
commit "fix: supprimer V2 LOOT-2"
must_reject "V2__create_hunt.sql est déjà fusionnée : ne la supprimez pas" changes "$base"

git checkout -q -b renommage "$base"
git mv "$dir/V2__create_hunt.sql" "$dir/V2__create_hunts.sql"
commit "fix: renommer V2 LOOT-2"
must_reject "V2__create_hunt.sql est déjà fusionnée : ne la renommez pas (V2__create_hunts.sql)" changes "$base"

# Une migration encore jamais fusionnée peut changer dans sa propre PR.
git checkout -q ajout
echo "create table hunt_step (id uuid, position int);" > "$dir/V3__create_hunt_step.sql"
commit "feat: compléter V3 LOOT-2"
must_pass changes "$base"

# Deux fichiers avec le même numéro, même écrit autrement (V02, V2.0, V2_0), sont refusés.
for name in V2__autre.sql V02__autre.sql V2.0__autre.sql V2_0__autre.sql; do
  git checkout -q -B doublon "$base"
  echo "select 1;" > "$dir/$name"
  commit "feat: doublon LOOT-2"
  must_reject "Deux migrations ont le numéro de version 2 : " duplicates
  grep -q "V2__create_hunt.sql" "$out/errors.txt"
  grep -q "$name" "$out/errors.txt"
done
# Des numéros proches mais distincts passent.
git checkout -q -B distincts "$base"
echo "select 1;" > "$dir/V2.1__complement.sql"
echo "select 1;" > "$dir/V20__autre.sql"
commit "feat: numéros distincts LOOT-2"
must_pass duplicates

# Deux PR ouvertes en même temps créent V3 : la première est fusionnée, la seconde est signalée.
git checkout -q -B pr-a "$base"
echo "create table badge (id uuid);" > "$dir/V3__create_badge.sql"
commit "feat: badges LOOT-3"
git checkout -q -B pr-b "$base"
echo "create table participation (id uuid);" > "$dir/V3__create_participation.sql"
commit "feat: participations LOOT-4"
must_pass collisions develop pr-b

git checkout -q develop
git merge -q --ff-only pr-a
must_pass collisions develop pr-a
must_reject "Deux migrations ont le numéro de version 3 : V3__create_badge.sql et V3__create_participation.sql" collisions develop pr-b
# Une fois la seconde fusionnée malgré tout, le contrôle de develop échoue aussi.
git -c commit.gpgsign=false merge -q --no-edit pr-b
must_reject "Deux migrations ont le numéro de version 3" duplicates

# Dans GitHub Actions, l'erreur est une annotation sur le fichier.
if GITHUB_ACTIONS=true bash "$checker" duplicates > "$out/annotations.txt" 2>&1; then
  echo "Échec : doublon accepté dans GitHub Actions." >&2
  exit 1
fi
grep -q "^::error file=$dir/V3__create_participation.sql::" "$out/annotations.txt"

echo "Contrôle des migrations : tous les cas passent."
