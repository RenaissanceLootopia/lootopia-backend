#!/usr/bin/env bash
# Après une fusion sur develop : signale par un commentaire chaque pull request ouverte vers develop dont une
# migration prend un numéro de version désormais utilisé sur develop. Les contrôles d'une PR ne se relancent
# pas quand sa branche cible avance, c'est donc ici que le doublon est vu au plus tôt.
# Variables : GH_TOKEN, GH_REPO. Lancé depuis une copie de develop avec l'historique.
set -euo pipefail

checker="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/check-migrations.sh"
summary=${GITHUB_STEP_SUMMARY:-/dev/stdout}
marker='<!-- migrations-en-double -->'
found=0

printf '## Migrations des pull requests ouvertes\n\n' >> "$summary"

for number in $(gh pr list --base develop --state open --limit 100 --json number --jq '.[].number'); do
  git fetch -q origin "pull/$number/head:refs/remotes/pr/$number"
  if errors=$(GITHUB_ACTIONS='' bash "$checker" collisions HEAD "refs/remotes/pr/$number" 2>&1); then
    continue
  fi
  found=1
  printf -- '- PR #%s : %s\n' "$number" "$errors" >> "$summary"
  printf '::warning::PR #%s : %s\n' "$number" "$errors"
  body=$(printf '%s\nUne migration de cette pull request prend un numéro de version déjà utilisé sur develop depuis la dernière fusion :\n\n%s\n\nRenommez-la avec le numéro libre suivant, sinon Flyway refusera de démarrer après la fusion.' \
    "$marker" "$errors")
  # Un seul commentaire par problème : pas de nouveau message à chaque fusion sur develop.
  comments=$(gh pr view "$number" --json comments --jq '.comments[].body')
  if ! grep -qF -- "$errors" <<< "$comments"; then
    gh pr comment "$number" --body "$body"
  fi
done

if (( found == 0 )); then
  printf 'Aucune pull request ouverte ne réutilise un numéro de version de develop.\n' >> "$summary"
fi
