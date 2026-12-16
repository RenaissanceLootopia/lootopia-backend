#!/usr/bin/env bash
# Crée ou met à jour les rulesets GitHub d'un dépôt à partir des fichiers JSON d'un dossier (ADR-011).
# Chaque fichier décrit un ruleset ; il est reconnu par son nom ("name"). Droit d'administration requis.
# Usage : bash scripts/apply-rulesets.sh RenaissanceLootopia/lootopia-backend .github/rulesets
set -euo pipefail

repo="${1:?Dépôt attendu, par exemple RenaissanceLootopia/lootopia-backend}"
dir="${2:-.github/rulesets}"

for file in "$dir"/*.json; do
  name=$(node -e 'console.log(JSON.parse(require("fs").readFileSync(process.argv[1], "utf8")).name)' "$file")
  id=$(gh api "repos/$repo/rulesets" --jq ".[] | select(.name == \"$name\") | .id")
  if [ -n "$id" ]; then
    gh api -X PUT "repos/$repo/rulesets/$id" --input "$file" >/dev/null
    echo "Ruleset « $name » mis à jour ($repo)."
  else
    gh api -X POST "repos/$repo/rulesets" --input "$file" >/dev/null
    echo "Ruleset « $name » créé ($repo)."
  fi
done
