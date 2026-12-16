#!/usr/bin/env bash
# Prépare le contenu de la page Confluence « Traçabilité des exigences » (LOOT-372) : télécharge la matrice
# de la dernière CI réussie des deux dépôts sur une branche, puis les regroupe. Le cahier des charges local,
# s'il est présent, ajoute les libellés et la liste des exigences sans test.
#
#   bash scripts/traceability-page.sh [branche]      # develop par défaut, main à une livraison
#
# Demande la CLI gh, connectée à un compte qui lit les deux dépôts.
set -euo pipefail

branch=${1:-develop}
root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
work="$root/target/tracabilite-page"
rm -rf "$work"
mkdir -p "$work"

for repo in backend frontend; do
  run=$(gh run list --repo "RenaissanceLootopia/lootopia-$repo" --workflow ci.yml --branch "$branch" \
    --status success --limit 1 --json databaseId --jq '.[0].databaseId')
  if [[ -z $run ]]; then
    printf 'Aucune CI réussie sur %s pour lootopia-%s.\n' "$branch" "$repo" >&2
    exit 1
  fi
  gh run download "$run" --repo "RenaissanceLootopia/lootopia-$repo" --name tracabilite --dir "$work/$repo"
done

node "$root/scripts/traceability.mjs" merge \
  --backend "$work/backend/tracabilite.json" \
  --frontend "$work/frontend/tracabilite.json" \
  --cahier "$root/02-cahier-des-charges.md" \
  --out "$work/page.md"

printf 'Contenu de la page écrit dans %s\n' "$work/page.md"
