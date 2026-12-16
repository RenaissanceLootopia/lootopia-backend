#!/usr/bin/env bash
# Écrit la description OpenAPI de l'API dans le fichier demandé (ADR-010).
# Usage : scripts/export-openapi.sh <destination> [révision git]
# Sans révision, décrit l'arbre de travail courant. Docker doit tourner (Testcontainers).
set -euo pipefail

destination=${1:?Fichier de destination requis}
ref=${2:-}
repo=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)
test_file=src/test/java/org/example/lootopiabackend/common/openapi/OpenApiSpecExportTest.java

mkdir -p "$(dirname "$destination")"
destination=$(cd "$(dirname "$destination")" && pwd)/$(basename "$destination")
rm -f "$destination"

source_dir=$repo
if [[ -n $ref ]]; then
  source_dir=$(mktemp -d)
  trap 'git -C "$repo" worktree remove --force "$source_dir"' EXIT
  git -C "$repo" worktree add --quiet --detach "$source_dir" "$ref"
  # Une révision antérieure à l'export n'a pas de description : le contrôle n'a pas de référence.
  if [[ ! -f $source_dir/$test_file ]]; then
    printf "Pas de test d'export dans %s : aucune description produite.\n" "$ref" >&2
    exit 0
  fi
fi

(cd "$source_dir" && ./mvnw -B -q test -Dtest=OpenApiSpecExportTest -Dsurefire.failIfNoSpecifiedTests=false)
cp "$source_dir/target/openapi.json" "$destination"
