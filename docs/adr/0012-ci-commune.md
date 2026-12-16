# ADR-012 : Contrôles de CI communs dans le dépôt lootopia-ci

Statut : Accepté
Date : 16/12/2026
Complète : [ADR-006](0006-versionnement-semantique.md), [ADR-011](0011-depots-publics-et-fusion-bloquee.md).

## Contexte

Le contrôle des commits conventionnels et la publication des versions (ADR-006) étaient recopiés dans les deux dépôts : `scripts/check-conventions.sh`, son test, le workflow `conventions.yml` et le dossier `.release` (règles de version, semantic-release, script de publication). Seule la mise à jour du numéro de version diffère : `pom.xml` côté backend, `package.json` et son verrou côté frontend. Une correction devait être faite deux fois, en deux pull requests, et les copies pouvaient diverger. D'autres contrôles communs arrivent (couverture de tests, génération des pages Confluence).

Les dépôts sont publics depuis ADR-011 : un dépôt public de l'organisation peut fournir des actions aux deux autres sans réglage particulier.

LOOT-374.

## Décision

- Un dépôt public `RenaissanceLootopia/lootopia-ci` porte les contrôles communs, avec son README, ses tests et sa propre CI.
- Ils y sont écrits sous forme d'actions composites : `conventions` (titre et commits de la PR) et `release` (semantic-release, journal, tag, release GitHub). Chaque dépôt garde son workflow et son job, qui appelle l'action comme une étape.
- Les dépôts appellent une version figée par tag, par exemple `@v1.0.0`, jamais `@main`. Un tag publié ne se déplace pas. Passer à une nouvelle version demande une pull request dans chaque dépôt.
- Ce qui est propre à un dépôt y reste : `.release/version.mjs` (lecture et écriture de la version), le checkout avec la clé de déploiement, et les fichiers à joindre à la release (le backend joint `openapi.json`, ADR-010).

## Alternatives écartées

- Workflows réutilisables (`workflow_call`). Ils mutualisent des jobs entiers, mais GitHub nomme alors le contrôle « job appelant / job appelé ». Les noms des contrôles obligatoires changeraient, et il faudrait modifier et réappliquer les rulesets de `main` et `develop` dans les deux dépôts. Le secret de la clé de déploiement devrait aussi traverser l'appel.
- Dépôt `RenaissanceLootopia/.github`. GitHub le réserve aux fichiers communs de l'organisation (profil, modèles d'issues) : on y aurait mélangé deux usages.
- Garder les copies et vérifier en CI qu'elles sont identiques. On aurait toujours deux corrections à faire.

## Conséquences

- Une correction des contrôles se fait une fois dans `lootopia-ci`, puis chaque dépôt passe au nouveau tag par une pull request, qui montre que la nouvelle version passe chez lui.
- Les noms des contrôles obligatoires ne changent pas : les rulesets restent tels quels.
- La publication ne tourne que sur `main` : un changement de l'action `release` n'est vérifié en conditions réelles qu'à la livraison suivante de chaque dépôt.
- Le validateur ne connaît plus le cas de la première installation sur `main` (commits antérieurs à la convention), devenu inutile puisque les deux dépôts ont déjà livré.
