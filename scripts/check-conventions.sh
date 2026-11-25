#!/usr/bin/env bash
set -euo pipefail

pattern='^(feat|fix|perf|refactor|docs|test|style|build|ci|chore)(\([[:alnum:]_./-]+\))?!?: [^[:space:]](.*[^[:space:]])? LOOT-[1-9][0-9]*$'

invalid=0
check_subject() {
  local label=$1 subject=$2
  if [[ ! $subject =~ $pattern ]]; then
    printf '%s invalide : %s\n' "$label" "$subject" >&2
    invalid=1
  fi
}

check_subject 'Titre de la PR' "${PR_TITLE:?Titre de la PR requis}"
base=${1:?SHA de la base requis}
head=${2:?SHA de la tête requis}

# Lors de l'installation sur main, les commits antérieurs à la convention restent valides.
if [[ ${BASE_REF:-} == main ]] && ! git cat-file -e "$base:scripts/check-conventions.sh" 2>/dev/null; then
  setup=$(git log --format=%H --diff-filter=A "$base..$head" -- scripts/check-conventions.sh)
  if [[ -n $setup ]]; then
    base=$(git rev-parse "$setup^")
  fi
fi

commits=$(git rev-list "$base..$head")
while IFS= read -r commit; do
  [[ -n $commit ]] || continue
  check_subject "Commit $commit" "$(git show -s --format=%s "$commit")"
done <<< "$commits"

if (( invalid )); then
  printf "Format attendu : feat(auth): ajouter la connexion LOOT-352\n" >&2
  exit 1
fi
