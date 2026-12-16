#!/usr/bin/env bash
# Compare la description OpenAPI d'une pull request à celle de sa branche cible (ADR-010).
# Usage : scripts/check-contract.sh <description cible> <description de la PR>
# Variables : PR_TITLE, BASE_SHA, HEAD_SHA, BASE_REF (develop ou main).
# Écrit la liste des changements dans le résumé du job et échoue sur une rupture non marquée (ADR-006).
set -euo pipefail

base_spec=${1:?Description de la branche cible requise}
head_spec=${2:?Description de la PR requise}
title=${PR_TITLE:?Titre de la PR requis}
base=${BASE_SHA:?SHA de la base requis}
head=${HEAD_SHA:?SHA de la tête requis}
image=${OASDIFF_IMAGE:-tufin/oasdiff:v1.45.0}
summary=${GITHUB_STEP_SUMMARY:-/dev/stdout}
# springdoc ne marque pas les champs de réponse comme obligatoires, alors que l'API les renvoie toujours,
# même à null : retirer l'un d'eux casse le front, ce fichier en fait donc une rupture.
levels="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/contract-severity-levels.txt"

report() { printf '%s\n' "$@" >> "$summary"; }

report "## Contrat de l'API" ""

if [[ ! -f $base_spec ]]; then
  report "La branche cible ne produit pas encore de description OpenAPI : rien à comparer."
  exit 0
fi

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
cp "$base_spec" "$work/base.json"
cp "$head_spec" "$work/head.json"
cp "$levels" "$work/levels.txt"

oasdiff() {
  docker run --rm -v "$work:/specs:ro" "$image" "$1" /specs/base.json /specs/head.json \
    --severity-levels /specs/levels.txt "${@:2}"
}

# Le titre anglais d'oasdiff est retiré, le reste de la liste est repris tel quel.
changes=$(oasdiff changelog -f markdown | sed '/^# API Changelog/d')
if grep -q 'No changes detected' <<< "$changes"; then
  report "Aucun changement de contrat par rapport à la branche cible."
  exit 0
fi
report "Changements par rapport à la branche cible (les ruptures portent :warning:) :" "$changes" ""

status=0
breaking=$(oasdiff breaking --fail-on ERR 2>&1) || status=$?
if (( status == 0 )); then
  report "Aucune rupture : les changements sont compatibles."
  exit 0
fi
if (( status != 1 )); then
  printf '%s\n' "$breaking" >&2
  exit "$status"
fi

# Une rupture est marquée par « ! » dans le titre ou par un pied de page BREAKING CHANGE (ADR-006).
# Vers main, la fusion garde les commits : un « ! » dans le titre d'un commit suffit aussi.
bang='^[a-z]+(\([^)]*\))?!: '
marked=false
if [[ $title =~ $bang ]]; then
  marked=true
elif git log --no-merges --format=%B "$base..$head" | grep -qE '^BREAKING[ -]CHANGE: '; then
  marked=true
elif [[ ${BASE_REF:-} == main ]] && git log --no-merges --format=%s "$base..$head" | grep -qE "$bang"; then
  marked=true
fi

if [[ $marked == true ]]; then
  report "Rupture de contrat marquée comme incompatible : contrôle réussi."
  exit 0
fi

report "Rupture de contrat non marquée. Ajouter \`!\` au titre de la PR, par exemple \`feat(chasse)!: ... LOOT-xxx\`, ou un pied de page \`BREAKING CHANGE:\` dans un commit. Si la rupture n'est pas voulue, rétablir le contrat."
printf '%s\n' "$breaking" >&2
printf "::error::Rupture de contrat non marquée : ajouter « ! » au titre de la PR ou un pied de page BREAKING CHANGE: (voir le résumé du job).\n" >&2
exit 1
