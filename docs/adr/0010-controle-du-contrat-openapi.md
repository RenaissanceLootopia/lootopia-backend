# ADR-010 : Publication du contrat OpenAPI et contrôle des ruptures en CI

Statut : Accepté
Date : 16/12/2026

## Contexte

springdoc-openapi décrit l'API depuis le code (ADR-009), mais la description n'existait qu'à l'exécution, sur `/api/docs/openapi.json`. Le front découvrait un changement d'API au moment de l'intégration, et rien ne vérifiait qu'une rupture réelle du contrat était marquée comme incompatible, alors que la version publiée en dépend (ADR-006). Le front veut aussi générer ses types depuis une description versionnée (LOOT-371) et la documentation Confluence veut se générer depuis le code (LOOT-378). LOOT-370.

## Décision

- Le test `OpenApiSpecExportTest` écrit la description dans `target/openapi.json`. Il réutilise le démarrage de l'application avec Testcontainers des autres tests, plutôt qu'un plugin Maven qui la démarrerait une seconde fois. Les routes de test (`/api/test-errors/**`) en sont exclues.
- Le job `verify` de la CI dépose ce fichier en artefact `openapi` à chaque exécution. Le job `release` le joint à la release GitHub de la version publiée.
- Le workflow « Contrat de l'API » tourne sur chaque PR vers `develop` et `main`. Il produit la description de la PR et celle du commit de base de la branche cible (`scripts/export-openapi.sh`), puis les compare avec oasdiff (`scripts/check-contract.sh`). La liste des changements va dans le résumé du job.
- oasdiff tourne dans son image Docker, en version fixée (`tufin/oasdiff:v1.45.0`). La même commande marche en local. Pour monter de version, changer `OASDIFF_IMAGE` dans le script, puis relancer `scripts/test-contract.sh`.
- Une rupture (route supprimée, champ obligatoire ajouté à une requête, champ retiré d'une réponse, changement de type, etc.) fait échouer le contrôle si elle n'est pas marquée comme le demande ADR-006 : `!` dans le titre de la PR ou pied de page `BREAKING CHANGE:` dans un commit. Vers `main`, un `!` dans le titre d'un commit suffit aussi, car la fusion de livraison garde les commits. Le contrôle échoue aussi vers `develop` : c'est là que se décide le titre du squash, et à la livraison il serait trop tard pour le corriger.
- springdoc ne marque pas les champs de réponse comme obligatoires, alors que l'API les renvoie toujours, même à `null`. `scripts/contract-severity-levels.txt` fait donc du retrait d'un champ de réponse une rupture.
- Le workflow se relance quand le titre de la PR change : une PR passe dès qu'on y ajoute la marque.

## Alternatives écartées

- Plugin Maven `springdoc-openapi-maven-plugin` : il démarre l'application et une base une seconde fois pendant le build.
- Versionner `openapi.json` dans le dépôt et vérifier qu'il est à jour : le diff du contrat se voit dans la PR, mais chaque changement de route demande de régénérer un fichier à la main, et les conflits sur ce fichier seraient fréquents.
- Réutiliser l'artefact `openapi` du dernier passage de la CI sur la branche cible : plus rapide, mais il peut manquer (CI encore en cours juste après une fusion, artefact expiré) ou ne pas correspondre au commit de base exact.
- Seulement avertir vers `develop` et bloquer vers `main` : la rupture serait découverte trop tard, au moment de la livraison.

## Conséquences

- Chaque PR démarre l'application deux fois de plus (environ deux minutes), en parallèle des autres contrôles.
- Comme pour les autres contrôles (ADR-005), GitHub n'empêche pas la fusion : l'équipe attend que « Ruptures de contrat » soit vert.
- La première PR qui ajoute l'export n'a pas de description de référence sur la branche cible : le contrôle le signale et passe.
- Le front peut prendre `openapi.json` dans la release du backend ou dans l'artefact d'une exécution de la CI.
