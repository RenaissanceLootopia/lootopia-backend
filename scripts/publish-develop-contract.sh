#!/usr/bin/env bash
# Publie le contrat OpenAPI de develop à une adresse publique stable (ADR-011) :
#   https://github.com/<dépôt>/releases/download/contrat-develop/openapi.json
# Les artefacts d'Actions demandent un compte GitHub même sur un dépôt public, une pré-release non.
# Usage, dans la CI : GH_REPO=owner/repo SHA=<commit vérifié> bash scripts/publish-develop-contract.sh openapi.json
set -euo pipefail

spec="${1:?Chemin de openapi.json attendu}"
: "${GH_REPO:?}" "${SHA:?}"
tag=contrat-develop

# Une exécution plus lente sur un commit plus ancien ne doit pas remplacer un contrat plus récent.
head=$(gh api "repos/$GH_REPO/commits/develop" --jq .sha)
if [ "$head" != "$SHA" ]; then
  echo "develop est déjà en $head, le contrat de $SHA n'est pas publié."
  exit 0
fi

notes="Contrat OpenAPI de develop au commit $SHA. Mis à jour par la CI à chaque push sur develop : ce n'est pas une version livrée (voir ADR-011)."

if gh release view "$tag" >/dev/null 2>&1; then
  # Le tag suit develop, pour que la pré-release montre le commit décrit.
  gh api -X PATCH "repos/$GH_REPO/git/refs/tags/$tag" -f sha="$SHA" -F force=true >/dev/null
  gh release upload "$tag" "$spec" --clobber
  gh release edit "$tag" --prerelease --notes "$notes"
else
  gh release create "$tag" "$spec" --target "$SHA" --prerelease --latest=false \
    --title "Contrat de develop" --notes "$notes"
fi
echo "Contrat de $SHA publié dans la pré-release $tag."
