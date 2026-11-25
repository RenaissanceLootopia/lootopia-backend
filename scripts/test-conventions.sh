#!/usr/bin/env bash
set -euo pipefail

validator="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/check-conventions.sh"
repo=$(mktemp -d)
trap 'rm -rf "$repo"' EXIT
cd "$repo"

git init -q
git config user.name "Test"
git config user.email "test@example.invalid"
git -c commit.gpgsign=false commit -qm "Historique avant la convention" --allow-empty
base=$(git rev-parse HEAD)

commit() {
  git -c commit.gpgsign=false commit -qm "$1" --allow-empty
}

check_pr() {
  PR_TITLE="$1" bash "$validator" "$base" "$(git rev-parse HEAD)"
}

must_reject() {
  local title=$1 expected=$2 output
  if output=$(check_pr "$title" 2>&1); then
    printf 'Échec : le validateur a accepté « %s ».\n' "$title" >&2
    exit 1
  fi
  if [[ $output != *"$expected"* ]]; then
    printf 'Diagnostic inattendu : %s\n' "$output" >&2
    exit 1
  fi
}

commit "feat(auth)!: changer le contrat LOOT-352"
commit "perf: réduire le temps de réponse LOOT-353"
check_pr "chore: préparer la livraison LOOT-352"
must_reject "LOOT-352 Ancien format" "Titre de la PR invalide"
must_reject "feat: sans clé Jira" "Titre de la PR invalide"
must_reject "feature: type inconnu LOOT-352" "Titre de la PR invalide"
must_reject "fix: description LOOT-352 texte" "Titre de la PR invalide"
must_reject "fix: LOOT-352" "Titre de la PR invalide"
commit "Commit intermédiaire invalide"
commit "fix: corriger le formulaire LOOT-354"
must_reject "fix: corriger le formulaire LOOT-354" "Commit $(git rev-parse HEAD~1) invalide"

# Seule la première livraison sur main reprend l'historique antérieur à la convention.
mkdir -p scripts
cp "$validator" scripts/check-conventions.sh
git add scripts/check-conventions.sh
commit "ci: installer les conventions LOOT-352"
BASE_REF=main check_pr "chore: installer les conventions LOOT-352"
commit "Ancien format ajouté après l'installation"
BASE_REF=main must_reject "chore: installer les conventions LOOT-352" "Commit $(git rev-parse HEAD) invalide"
