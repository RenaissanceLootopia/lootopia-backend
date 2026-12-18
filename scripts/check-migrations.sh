#!/usr/bin/env bash
# Contrôles des migrations Flyway versionnées (fichiers V*.sql de src/main/resources/db/migration).
# Une migration déjà fusionnée ne change plus : Flyway compare son checksum à celui enregistré en base et
# refuse de démarrer s'il diffère. Une correction s'écrit dans une nouvelle migration.
#
# Usage :
#   scripts/check-migrations.sh changes <base> [tête]     V*.sql de <base> modifiés, renommés ou supprimés
#   scripts/check-migrations.sh duplicates [révision]     deux V*.sql avec le même numéro de version
#   scripts/check-migrations.sh collisions <cible> <pr>   numéros ajoutés par <pr> déjà pris sur <cible>
# Les révisions sont des SHA ou des références git. Code de sortie 1 si un contrôle échoue.
set -euo pipefail

dir=${MIGRATIONS_DIR:-src/main/resources/db/migration}

fail() {
  local file=$1 message=$2
  if [[ ${GITHUB_ACTIONS:-} == true ]]; then
    printf '::error file=%s::%s\n' "$file" "$message"
  else
    printf 'Erreur : %s\n' "$message" >&2
  fi
}

# V*.sql d'une révision, un chemin complet par ligne.
versioned_files() {
  git ls-tree -r --name-only "$1" -- "$dir/" | grep -E "^$dir/V[^/]*__[^/]*\.sql$" || true
}

# Numéro de version au sens de Flyway : V1_2__x et V1.2__x valent 1.2, les zéros en tête et les « .0 »
# en fin ne comptent pas (V01 et V1.0 valent 1).
version_of() {
  local name=${1##*/}
  local raw=${name#V}
  raw=${raw%%__*}
  local IFS=.
  local parts=() part
  for part in ${raw//_/.}; do
    part=$((10#$part))
    parts+=("$part")
  done
  while (( ${#parts[@]} > 1 )) && [[ ${parts[-1]} == 0 ]]; do
    unset 'parts[-1]'
  done
  printf '%s' "${parts[*]}"
}

# Lit des chemins de migrations sur l'entrée standard et signale chaque numéro présent plusieurs fois.
report_duplicates() {
  local status=0 file version
  declare -A first=()
  while IFS= read -r file; do
    [[ -z $file ]] && continue
    version=$(version_of "$file")
    if [[ -n ${first[$version]:-} ]]; then
      fail "$file" "Deux migrations ont le numéro de version $version : ${first[$version]##*/} et ${file##*/}. Renommez celle qui n'est pas encore fusionnée avec le numéro libre suivant."
      status=1
    else
      first[$version]=$file
    fi
  done
  return "$status"
}

check_changes() {
  local base=${1:?Révision de base requise} head=${2:-HEAD} status=0 kind old new
  declare -A merged=()
  while IFS= read -r old; do
    [[ -n $old ]] && merged[$old]=1
  done < <(versioned_files "$base")

  while IFS=$'\t' read -r kind old new; do
    [[ -z ${merged[$old]:-} ]] && continue
    case $kind in
      M*) fail "$old" "La migration ${old##*/} est déjà fusionnée : ne la modifiez pas. Écrivez une nouvelle migration avec le numéro libre suivant." ;;
      D*) fail "$old" "La migration ${old##*/} est déjà fusionnée : ne la supprimez pas. Écrivez une nouvelle migration qui annule ce qu'elle fait." ;;
      R*) fail "$old" "La migration ${old##*/} est déjà fusionnée : ne la renommez pas (${new##*/}). Gardez son nom et écrivez une nouvelle migration." ;;
      *) continue ;;
    esac
    status=1
  done < <(git diff --name-status --find-renames "$base" "$head" -- "$dir/")
  return "$status"
}

check_duplicates() {
  versioned_files "${1:-HEAD}" | report_duplicates
}

check_collisions() {
  local target=${1:?Branche cible requise} pr=${2:?Révision de la PR requise}
  local fork
  fork=$(git merge-base "$target" "$pr")
  # Ce que la branche cible contient déjà, puis ce que la PR ajoute depuis qu'elle en est partie.
  {
    versioned_files "$target"
    git diff --name-only --diff-filter=A "$fork" "$pr" -- "$dir/" | grep -E "^$dir/V[^/]*__[^/]*\.sql$" || true
  } | awk '!seen[$0]++' | report_duplicates
}

case ${1:-} in
  changes) check_changes "${@:2}" ;;
  duplicates) check_duplicates "${@:2}" ;;
  collisions) check_collisions "${@:2}" ;;
  *)
    sed -n '2,10p' "$0" >&2
    exit 2
    ;;
esac
