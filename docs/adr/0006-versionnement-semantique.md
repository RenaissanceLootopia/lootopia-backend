# ADR-006 : versionnement sémantique et livraisons

Statut : Accepté
Date : 25/11/2026

## Contexte

Lootopia livre le backend et le frontend séparément. LOOT-352 demande un numéro de version, un journal et une release GitHub pour chaque livraison. Le numéro se calcule à partir des commits livrés.

## Décision

Chaque dépôt utilise Conventional Commits et semantic-release. GitHub Actions valide le titre et les commits des PR vers `develop` et `main`. Écrire le titre en français au format `type(portée): description LOOT-xxx`. La portée peut être omise. Exemple : `feat(auth): inscrire un utilisateur LOOT-332`.

| Changement | Effet |
| --- | --- |
| `feat` | Version mineure |
| `fix`, `perf` | Version corrective |
| `refactor`, `docs`, `test`, `style`, `build`, `ci`, `chore` seuls | Aucune livraison |
| `!` après le type ou la portée, ou pied de page `BREAKING CHANGE:` | Version mineure en 0.x, version majeure dès 1.0.0 |

Chaque dépôt démarre à `0.1.0`. La première fusion de mise en place sur `main` doit contenir la CI de versionnement et les changements techniques préalables. Elle publie la version de départ. Les commits antérieurs à l'installation du validateur restent dans l'historique.

Pour un ticket, fusionner vers `develop` en squash et conserver le titre conventionnel. Si la rupture est décrite par un pied de page, le conserver aussi dans le message final. Pour une livraison, ouvrir une PR de `develop` vers `main` avec un titre conventionnel, par exemple `chore(release): préparer la livraison LOOT-352`. Utiliser un commit de fusion et remettre ce titre dans son message pour conserver les commits et leurs pieds de page. Réintégrer `main` dans `develop` après chaque publication avec un commit de fusion conventionnel.

Après le passage de la CI sur `main`, semantic-release calcule la prochaine version et les notes. L'action met à jour le `pom.xml` ou le `package.json` et son verrou npm, puis `CHANGELOG.md`. Elle pousse le commit et le tag `vX.Y.Z` ensemble, puis crée la release GitHub. Si la création de la release échoue après le tag, relancer l'action pour reprendre la publication.

Pour la première livraison de production, ouvrir le workflow **CI** (backend) ou **ci** (frontend) dans Actions, sélectionner `main` et activer `first-production`. Le workflow relance les vérifications puis publie `1.0.0`.

## Alternative écartée

Release Please prend en charge la règle des ruptures en 0.x, mais ajoute une PR de publication après la fusion vers `main`. Sa stratégie Maven prévoit également une version SNAPSHOT après publication. Semantic-release permet de calculer la livraison lors de la fusion existante. Le script GitHub Actions publie le commit et le tag dans une même opération Git.

## Conséquences

Les deux historiques de versions sont indépendants. Les permissions d'écriture du jeton GitHub sont limitées à la tâche de publication sur `main`. Comme prévu dans l'[ADR-005](0005-ci-sans-blocage-de-fusion.md), l'équipe attend que le contrôle des conventions soit vert avant de fusionner. GitHub ne peut imposer ce contrôle qu'avec la protection de branche.
