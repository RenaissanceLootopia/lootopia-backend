# ADR-011 : Dépôts publics et fusion bloquée quand la CI échoue

Statut : Accepté
Date : 16/12/2026
Remplace : [ADR-005](0005-ci-sans-blocage-de-fusion.md). Complète : [ADR-010](0010-controle-du-contrat-openapi.md).

## Contexte

ENF-015 demande que la fusion soit impossible quand la CI échoue. ADR-005 avait gardé les deux dépôts privés sur le plan gratuit de GitHub, où la protection de branche et les rulesets ne sont pas disponibles : ne pas fusionner une PR rouge n'était qu'une règle d'équipe. L'équipe a décidé de rendre les dépôts publics pour lever cette limite.

Deux contraintes viennent avec :

- sur `main`, le job « Publier la version » (ADR-006) pousse lui-même le commit de version et le tag `vX.Y.Z`. Une règle qui impose une PR sur `main` bloquerait ce push. GitHub refuse l'application GitHub Actions comme exception d'un ruleset dans un dépôt d'organisation (« must be part of the ruleset source or owner organization ») ;
- `npm run api:sync` du front (LOOT-371) lit le contrat OpenAPI du backend avec la CLI `gh`, parce que les dépôts étaient privés. Une release se lit sans compte sur un dépôt public, mais pas un artefact d'Actions : le contrat de `develop`, pris jusqu'ici dans l'artefact `openapi`, a besoin d'une autre adresse publique.

LOOT-385.

## Décision

- Les dépôts `lootopia-backend` et `lootopia-frontend` sont publics.
- Chaque dépôt a deux rulesets, « Protection de main » et « Protection de develop », décrits en JSON dans `.github/rulesets/` et appliqués avec `bash scripts/apply-rulesets.sh <dépôt> <dossier>` (script du backend). Sur les deux branches :
  - fusion uniquement par pull request, sans relecture obligatoire (l'équipe est de quatre et la CI porte les contrôles) ;
  - contrôles obligatoires, venant de GitHub Actions : « Build et tests », « Validation des commits et du titre » et « Ruptures de contrat » pour le backend, « verifications » et « Validation des commits et du titre » pour le frontend ;
  - pas de force push ni de suppression de la branche.
- Sur `main` seulement, les clés de déploiement du dépôt peuvent passer outre le ruleset. Chaque dépôt a une seule clé de déploiement en écriture, « Publication des versions (CI, ADR-011) », dont la clé privée est le secret Actions `RELEASE_DEPLOY_KEY`. Le job « Publier la version » fait son checkout avec cette clé (`ssh-key`) et pousse ainsi le commit de version et le tag ; la release GitHub reste créée avec le jeton d'Actions. Les clés de déploiement ont été autorisées dans les réglages de l'organisation pour cela.
- Le ruleset « protect-main » créé le 24/11 sur le backend (PR et une approbation sur `main`, sans exception), resté sans effet tant que le dépôt était privé, est remplacé par « Protection de main ».
- Le retour de `main` dans `develop` après une livraison passe par une pull request de `main` vers `develop`, fusionnée par un commit de fusion.
- Le contrôle « Ruptures de contrat » n'est plus sauté quand seule la description de la PR change : un job sauté compte comme réussi pour un ruleset, et il masquerait un échec précédent sur le même commit.
- Le contrat de `develop` est publié dans une pré-release au tag fixe `contrat-develop`, mise à jour par le job « Publier le contrat de develop » à chaque push sur `develop` (`scripts/publish-develop-contract.sh`). Le tag suit le dernier commit publié. Le contrat est lisible sans compte à `https://github.com/RenaissanceLootopia/lootopia-backend/releases/download/contrat-develop/openapi.json`, comme celui d'une version livrée à `.../releases/download/vX.Y.Z/openapi.json`. Le front n'a plus besoin de `gh`.

## Alternatives écartées

- Rester privé et prendre GitHub Team : payant, pas justifié pour un prototype.
- Protection de branche classique plutôt que rulesets : elle peut dispenser une application de la pull request, mais pas des contrôles obligatoires. Le commit de version, poussé directement sur `main`, serait refusé faute de contrôles.
- Application GitHub Actions en exception du ruleset : refusée par GitHub dans un dépôt d'organisation.
- GitHub App propre à l'organisation, avec `actions/create-github-app-token` : plus de réglages (création, installation, deux secrets) pour le même résultat.
- Jeton personnel pour la publication : attaché à une personne, qui pourrait quitter l'organisation.
- Une approbation obligatoire sur `main` : à quatre, la CI porte les contrôles, et la livraison resterait bloquée en l'absence d'un relecteur.
- GitHub Pages pour le contrat de `develop` : un réglage et un environnement de plus, pour un seul fichier.
- Committer le contrat de `develop` dans une branche dédiée : la CI pousserait un commit à chaque fusion, pour un historique qui n'intéresse personne.

## Conséquences

- ENF-015 est rempli : une PR dont un contrôle est rouge, ou n'a pas encore tourné, ne peut pas être fusionnée, ni par un membre de l'équipe ni par un administrateur.
- Le code, l'historique, les issues et les exécutions de la CI sont visibles de tous. L'historique a été relu avant le passage en public : aucun secret, seulement des valeurs d'exemple et les mots de passe du jeu de démonstration, publics par choix (LOOT-361). La règle « aucun secret dans le dépôt » devient plus importante encore.
- Renommer un job obligatoire, ou en ajouter un, demande de mettre à jour `.github/rulesets/` et de relancer `scripts/apply-rulesets.sh` dans la même PR. Sinon les PR attendent un contrôle qui ne viendra plus.
- Modifier un ruleset passe par un administrateur de l'organisation.
- Toute clé de déploiement du dépôt peut écrire sur `main` sans PR : n'en ajouter aucune autre. Si la clé fuit, la supprimer dans les réglages du dépôt et en recréer une avec son secret. Si `RELEASE_DEPLOY_KEY` manque, le job de publication échoue au checkout.
- Le frontend a sa clé et son secret, mais son job « Publier la version » a disparu de `ci.yml` lors d'une fusion de `main` dans `develop` le 25/11 : à rétablir, avec `ssh-key`, dans un ticket à part.
- La pré-release `contrat-develop` apparaît dans la liste des releases du backend. Elle n'est jamais marquée « Latest » et semantic-release l'ignore, son tag ne suit pas le format `vX.Y.Z`.
