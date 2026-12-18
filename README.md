# Lootopia, backend

API du prototype Lootopia (chasse au trésor par étapes). Spring Boot 4, Java 21, PostgreSQL, Flyway.

Les choix techniques sont expliqués dans [docs/adr](docs/adr/README.md).

## Prérequis

- Java 21 (Maven n'est pas nécessaire, le wrapper `./mvnw` le télécharge)
- Docker, avec Docker Compose (pour la base locale et pour les tests)

## Configuration

Toute la configuration passe par des variables d'environnement. Pour travailler en local, il suffit de copier le modèle :

```
cp .env.example .env
```

Le fichier `.env` est lu à la fois par Docker Compose et par l'API. Il n'est jamais commité.

| Variable | Rôle |
|---|---|
| DB_NAME, DB_USERNAME, DB_PASSWORD | Base PostgreSQL créée par Docker Compose |
| DB_PORT | Port exposé par la base en local (5432 par défaut) |
| DB_URL | URL JDBC utilisée par l'API |
| FRONTEND_URL | URL du front autorisée par CORS, plusieurs valeurs possibles séparées par des virgules |
| JWT_SECRET | Clé de signature des jetons d'accès, 32 caractères minimum (voir [ADR-007](docs/adr/0007-jwt-resource-server.md)). L'API ne démarre pas sans elle |
| API_DOCS_ENABLED | Facultatif, `true` par défaut. Mettre `false` en production pour couper la documentation de l'API (voir [ADR-009](docs/adr/0009-documentation-openapi.md)) |

## Lancer la base

```
docker compose up -d
```

Pour l'arrêter : `docker compose down` (ajouter `-v` pour effacer aussi les données).

## Lancer l'API

```
./mvnw spring-boot:run
```

L'API écoute sur http://localhost:8080. Au démarrage, Flyway applique les migrations de `src/main/resources/db/migration`. Le schéma n'est jamais modifié par Hibernate : toute évolution passe par un nouveau fichier de migration (`V2__description.sql`, etc.), et on ne modifie jamais une migration déjà fusionnée.

## Migrations Flyway figées

Flyway enregistre en base le checksum de chaque migration appliquée et refuse de démarrer si un fichier a changé depuis. Une migration déjà fusionnée ne se modifie donc plus, ne se renomme plus et ne se supprime plus : la moindre retouche casserait toutes les bases existantes, dont la recette. Pour corriger ou annuler une migration, écrire une nouvelle migration avec le numéro libre suivant.

La CI le vérifie avec `scripts/check-migrations.sh`, à l'étape « Migrations Flyway » du job « Build et tests » :

- sur une pull request, elle échoue si un fichier `V*.sql` présent sur la branche cible est modifié, renommé ou supprimé, avec un message qui nomme le fichier. Une migration ajoutée par la PR elle-même peut encore changer tant que la PR n'est pas fusionnée ;
- sur une pull request et à chaque push, elle échoue si deux migrations ont le même numéro de version au sens de Flyway (`V2`, `V02`, `V2.0` et `V2_0` sont le même numéro).

Deux PR ouvertes en même temps peuvent créer le même numéro sans le voir, car leurs contrôles ne se relancent pas quand `develop` avance. Après chaque fusion sur `develop`, le job « Migrations des PR ouvertes » compare donc les migrations de chaque PR ouverte vers `develop` à celles de `develop`, et commente la PR qui réutilise un numéro déjà pris. Relancer ses contrôles ou y pousser un commit fait aussi échouer l'étape « Migrations Flyway ».

En local :

```bash
bash scripts/check-migrations.sh changes develop   # migrations de develop touchées par la branche courante
bash scripts/check-migrations.sh duplicates        # numéros en double dans la branche courante
bash scripts/test-migrations.sh                    # tests du contrôle
```

## Charger le jeu de démonstration

Pour tester les écrans ou préparer une démonstration sans tout ressaisir, une commande crée deux comptes et des chasses prêtes à l'emploi (EF-033, CR-10). La base doit tourner (`docker compose up -d`) :

```
./mvnw spring-boot:run -Dspring-boot.run.profiles=demo
```

L'API démarre normalement et charge le jeu au passage ; on peut la laisser tourner ou l'arrêter et la relancer sans le profil. Avec le jar (en recette par exemple), la même chose s'écrit `java -jar <jar de l'API> --spring.profiles.active=demo`, ou avec la variable `SPRING_PROFILES_ACTIVE=demo` le temps d'un démarrage.

Comptes de démonstration. Ces mots de passe sont publics : ils ne servent qu'à la démonstration et ne doivent jamais être réutilisés pour un vrai compte.

| Rôle | E-mail | Mot de passe |
|---|---|---|
| Organisateur | organisateur.demo@lootopia.example | Demo-Organisateur-2026 |
| Joueur | joueur.demo@lootopia.example | Demo-Joueur-2026 |

Chasses de l'Organisateur de démonstration :

- « Les secrets de l'île de Nantes », publiée, 3 étapes ;
- « Promenade au Jardin des Plantes », publiée, 2 étapes ;
- « Brouillon : énigmes du château des ducs », en brouillon et volontairement incomplète, pour voir le statut et la liste des manques dans le tableau de bord.

Les réponses attendues des étapes sont dans `src/main/java/org/example/lootopiabackend/demo/DemoData.java`.

À savoir :

- Le jeu n'est jamais chargé sans le profil `demo` : ni au démarrage normal, ni en production. Ne pas activer ce profil en production.
- Il passe par les services de l'application : mots de passe hachés avec BCrypt (RG-02), publication refusée si une chasse est incomplète (RG-05), événements `HUNT_CREATED` et `HUNT_PUBLISHED` écrits dans le journal comme pour une saisie à la main.
- Relancer la commande ne crée pas de doublon : un compte est reconnu par son e-mail, une chasse par son titre chez l'Organisateur de démonstration. Seul ce qui manque est créé, rien n'est modifié ni effacé. Pour repartir du jeu d'origine, vider la base (`docker compose down -v`, puis `docker compose up -d`) et relancer la commande.
- Si l'une des deux adresses existe déjà avec un autre rôle, le chargement s'arrête avec un message qui l'explique : supprimer ce compte puis relancer.

## Documentation de l'API

Une fois l'API lancée :

- Swagger UI : http://localhost:8080/api/docs/swagger-ui.html
- Description OpenAPI en JSON, pour générer des types ou des réponses simulées côté front : http://localhost:8080/api/docs/openapi.json

Pour essayer une route protégée, appeler `POST /api/auth/login`, copier `accessToken` de la réponse, cliquer sur Authorize et le coller (sans le préfixe `Bearer`). Le jeton reste mémorisé au rechargement de la page. Voir [ADR-009](docs/adr/0009-documentation-openapi.md).

## Contrat de l'API et ruptures

La description OpenAPI est aussi produite sans lancer l'API, par les tests : `./mvnw verify` écrit `target/openapi.json`. La CI la dépose en artefact `openapi` à chaque exécution du job « Build et tests » et la joint à chaque release GitHub. Pour générer des types côté front, prendre ce fichier plutôt que celui de l'API lancée en local. Voir [ADR-010](docs/adr/0010-controle-du-contrat-openapi.md).

Deux adresses publiques, lisibles sans compte GitHub ([ADR-011](docs/adr/0011-depots-publics-et-fusion-bloquee.md)) :

- contrat de `develop`, mis à jour à chaque push par le job « Publier le contrat de develop » : `https://github.com/RenaissanceLootopia/lootopia-backend/releases/download/contrat-develop/openapi.json` (pré-release `contrat-develop`, dont le tag suit le commit publié) ;
- contrat d'une version livrée : `https://github.com/RenaissanceLootopia/lootopia-backend/releases/download/vX.Y.Z/openapi.json`.

Sur chaque pull request vers `develop` ou `main`, le workflow « Contrat de l'API » compare la description de la PR à celle de la branche cible avec [oasdiff](https://github.com/oasdiff/oasdiff). La liste des changements s'affiche dans le résumé du job « Ruptures de contrat ».

Une rupture fait échouer ce contrôle tant qu'elle n'est pas marquée. Sont des ruptures, par exemple : une route supprimée, un champ obligatoire ajouté à une requête, un champ retiré d'une réponse, un type changé. Pour la marquer :

- ajouter `!` au titre de la PR, par exemple `feat(chasse)!: renommer le champ du catalogue LOOT-xxx` (le contrôle se relance dès que le titre change) ;
- ou ajouter un pied de page `BREAKING CHANGE: ce qui casse` dans un commit, après une ligne vide, et le garder dans le message du squash.

Si la rupture n'est pas voulue, rétablir le contrat plutôt que la marquer. Ajouter une route ou un champ facultatif ne demande aucune marque.

Pour faire la comparaison en local (Docker doit tourner) :

```
bash scripts/export-openapi.sh target/contract/head.json
bash scripts/export-openapi.sh target/contract/base.json origin/develop
PR_TITLE="feat: mon titre LOOT-xxx" BASE_SHA=$(git merge-base origin/develop HEAD) HEAD_SHA=HEAD \
  bash scripts/check-contract.sh target/contract/base.json target/contract/head.json
```

## Règles de fusion

Le dépôt est public et ses branches `main` et `develop` sont protégées par des rulesets GitHub ([ADR-011](docs/adr/0011-depots-publics-et-fusion-bloquee.md)) : fusion uniquement par pull request, contrôles « Build et tests », « Validation des commits et du titre » et « Ruptures de contrat » obligatoires et verts, ni force push ni suppression. Sur `main`, seule la clé de déploiement du dépôt peut pousser directement : le job « Publier la version » l'utilise (secret `RELEASE_DEPLOY_KEY`) pour le commit et le tag de version. N'ajoutez pas d'autre clé de déploiement. Après une livraison, `main` revient dans `develop` par une pull request, fusionnée par un commit de fusion.

Les rulesets sont décrits dans `.github/rulesets/`. Après une modification (job obligatoire renommé ou ajouté, par exemple), un administrateur de l'organisation les applique :

```
bash scripts/apply-rulesets.sh RenaissanceLootopia/lootopia-backend .github/rulesets
```

Le même script applique ceux du frontend, depuis le dossier `.github/rulesets` de ce dépôt.

## Contrôles communs aux deux dépôts

Le contrôle des commits conventionnels (« Validation des commits et du titre »), la publication des versions (« Publier la version ») et le résumé de couverture ne sont pas écrits dans ce dépôt : ce sont les actions `conventions`, `release` et `coverage` du dépôt [lootopia-ci](https://github.com/RenaissanceLootopia/lootopia-ci), appelées depuis `.github/workflows/conventions.yml` et `ci.yml` dans une version figée par tag ([ADR-012](docs/adr/0012-ci-commune.md)). Seul `.release/version.mjs`, qui lit et écrit la version du `pom.xml`, est propre au backend. Pour corriger un de ces contrôles, ouvrir une pull request dans lootopia-ci, puis passer au nouveau tag ici et dans le frontend.

## Matrice de traçabilité

Chaque test qui vérifie une exigence du cahier des charges la cite, dans la Javadoc de la classe (l'exigence vaut alors pour toute la classe), dans celle de la méthode, dans un commentaire à l'intérieur du test ou dans un nom de cas paramétré. Format attendu : `EF-001`, `RG-01`, `ENF-001` (trois chiffres pour EF et ENF, deux pour RG). Les cas fournis par une `@MethodSource` comptent pour le test qui l'utilise.

```
node scripts/traceability.mjs scan --repo backend src/test
```

affiche la matrice exigence, fichier, test. En CI, l'étape « Matrice de traçabilité » du job « Build et tests » la met dans le résumé du job et dans l'artefact `tracabilite` (Markdown et JSON), et signale par une annotation chaque identifiant mal formé (`RG5`, `RG-5`, `EF-01`) sans faire échouer la CI. Le script est le même dans les deux dépôts : une modification se fait dans les deux.

La page Confluence « Traçabilité des exigences » regroupe le backend et le frontend. Elle se régénère à chaque livraison, ou quand on veut la rafraîchir :

```
bash scripts/traceability-page.sh main      # ou develop, par défaut
```

Le script prend la matrice de la dernière CI réussie des deux dépôts sur la branche (CLI `gh` nécessaire) et écrit `target/tracabilite-page/page.md`, à recopier dans la page. Si `02-cahier-des-charges.md` est présent en local, la page donne aussi le libellé court de chaque exigence et la liste de celles qu'aucun test ne cite ; le cahier lui-même ne quitte pas le poste.

## Lancer les tests

```
./mvnw verify
```

Docker doit tourner : les tests d'intégration démarrent leur propre PostgreSQL avec Testcontainers, ils n'utilisent pas la base de Docker Compose.

La même commande tourne dans la CI GitHub Actions sur chaque pull request vers `develop` et `main`.

### Couverture des tests

`./mvnw verify` mesure aussi la couverture avec JaCoCo. Le rapport est écrit dans `target/site/jacoco` : `index.html` à ouvrir dans un navigateur, `jacoco.xml` et `jacoco.csv` pour les outils. Ne sont pas mesurés : le paquet `demo` (jeu de démonstration), les classes de configuration (`*Config`) et `LootopiaBackendApplication`. La liste est dans le `pom.xml`.

Dans la CI, le job « Build et tests » écrit dans son résumé la couverture du projet (lignes et branches) et, sur une pull request, celle des fichiers Java modifiés, avec l'action `coverage` de lootopia-ci. Le rapport HTML complet est dans l'artefact `couverture` du workflow. Aucun seuil ne fait échouer la CI pour l'instant (ENF-014).

### Tests de mutation

La couverture dit quelles lignes les tests exécutent, pas s'ils détectent une erreur. PIT (pitest) le vérifie : il modifie le code compilé des règles métier (condition inversée, limite décalée, appel supprimé, valeur de retour changée) et relance les tests. Un mutant est « tué » si au moins un test échoue, « survivant » sinon. Le score de mutation est la part de mutants tués.

```bash
./mvnw test-compile pitest:mutationCoverage
```

Docker doit tourner (les tests d'intégration démarrent PostgreSQL). Comptez une dizaine de minutes. Le rapport est écrit dans `target/pit-reports` : `index.html` à ouvrir dans un navigateur, `mutations.xml` pour les outils. `node scripts/mutation-summary.mjs` en donne le résumé en Markdown.

Le périmètre est limité aux classes de règles métier, listées dans le `pom.xml` : `PublicationRequirements`, `HuntService`, `HuntStepService`, `LoginService` et `TokenService`. Pour viser une seule classe ou un seul test : `-DtargetClasses=org.example.lootopiabackend.hunt.PublicationRequirements -DtargetTests=org.example.lootopiabackend.hunt.PublicationRequirementsTest`.

Sous Windows, PIT ne trouve pas les classes de test quand le chemin du dépôt contient un caractère accentué (par exemple « Projet d'étude ») : tous les mutants sortent alors « sans couverture ». Lancer la commande depuis une copie du dépôt dans un dossier sans accent.

Dans la CI, le workflow « Tests de mutation » lance la même commande à la demande (onglet Actions, « Run workflow ») et chaque lundi sur `develop`. Il écrit le score par classe et la liste des mutants survivants dans le résumé du job, et publie le rapport HTML dans l'artefact `mutation`. Il ne tourne pas sur les pull requests à cause de sa durée, et aucun seuil ne le fait échouer.

## Format des erreurs

Toutes les erreurs sont renvoyées en `application/problem+json` (RFC 9457), voir [ADR-003](docs/adr/0003-format-des-erreurs.md). Pour signaler une erreur métier depuis un service :

```java
throw new ApiException(ApiErrorType.CONFLICT, "Cet e-mail est déjà utilisé.");
```

Le message est renvoyé tel quel au client, il doit donc être en français et sans détail technique.

## Journal des événements sensibles

Les événements listés dans RG-17 (connexions, blocages, accès refusés, actions sur les chasses, suppression de compte) sont écrits dans la table `audit_event`. Depuis un service :

```java
auditService.record(AuditEventType.HUNT_PUBLISHED, CurrentUser.idOrNull(), "chasse " + hunt.getId());
```

L'événement est écrit dans sa propre transaction : il reste même si la requête échoue ensuite. Le détail ne doit jamais contenir de mot de passe, de jeton, d'e-mail saisi ni d'adresse IP. Les accès refusés (403) sont journalisés automatiquement par le traitement des erreurs, il n'y a rien à ajouter dans les contrôleurs.
