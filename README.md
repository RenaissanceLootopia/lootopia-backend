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

## Documentation de l'API

Une fois l'API lancée :

- Swagger UI : http://localhost:8080/api/docs/swagger-ui.html
- Description OpenAPI en JSON, pour générer des types ou des réponses simulées côté front : http://localhost:8080/api/docs/openapi.json

Pour essayer une route protégée, appeler `POST /api/auth/login`, copier `accessToken` de la réponse, cliquer sur Authorize et le coller (sans le préfixe `Bearer`). Le jeton reste mémorisé au rechargement de la page. Voir [ADR-009](docs/adr/0009-documentation-openapi.md).

## Lancer les tests

```
./mvnw verify
```

Docker doit tourner : les tests d'intégration démarrent leur propre PostgreSQL avec Testcontainers, ils n'utilisent pas la base de Docker Compose.

La même commande tourne dans la CI GitHub Actions sur chaque pull request vers `main`.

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
