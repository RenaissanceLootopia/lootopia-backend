# ADR-009 : Documentation interactive de l'API avec springdoc-openapi

Statut : Accepté
Date : 16/12/2026

## Contexte

Le contrat de l'API n'existait que sur la page Confluence « Routes de l'API », tenue à la main. Le sprint 3 ajoute une dizaine de routes et le front doit les simuler puis s'y brancher (LOOT-368). Il faut une description générée depuis le code, que l'on peut lire et essayer, et qui reste vraie quand le code change.

Contraintes : Spring Boot 4 (ADR-001), toute route hors `/api/auth/**` exige un jeton (ADR-002, ADR-007), erreurs au format RFC 9457 avec les propriétés `errors`, `missing` et `retryAfterSeconds` (ADR-003). En recette, le proxy ne transmet que `/api/*` à l'API (ADR-008).

## Décision

- Dépendance `springdoc-openapi-starter-webmvc-ui` en version 3.x, la branche compatible avec Spring Boot 4. Elle génère la description OpenAPI 3 depuis les contrôleurs et sert Swagger UI.
- Adresses : la description JSON sur `/api/docs/openapi.json`, Swagger UI sur `/api/docs/swagger-ui.html`. Toutes deux restent sous `/api/docs/` et passent par le proxy de recette sans règle supplémentaire.
- Exposition : active par défaut, en local et en recette, pour que le front puisse générer ses types depuis l'une ou l'autre. La variable `API_DOCS_ENABLED=false` la coupe, à mettre en production.
- Accès : la documentation se lit sans jeton. Les routes qu'elle décrit gardent exactement les mêmes exigences de sécurité. Swagger UI propose un bouton Authorize pour saisir un jeton d'accès et essayer les routes protégées.
- Erreurs : `OpenApiConfig` ajoute à chaque route le jeton et la réponse 401 hors `/api/auth`, la réponse 400 quand il y a un corps validé, et décrit toutes les réponses d'erreur avec un schéma `ProblemDetail` qui suit le format réel. Les erreurs propres à une route (409, 429...) se déclarent dans le contrôleur avec `@ApiResponse` et une description, le schéma est ajouté automatiquement.
- La page Confluence « Routes de l'API » reste la référence lisible pour l'équipe (rôle, règles métier, codes de réponse). Elle renvoie vers Swagger UI pour le détail des champs et continue d'être mise à jour par chaque story.

## Alternatives écartées

- Écrire un fichier OpenAPI à la main et générer le code à partir de lui : contrat plus maîtrisé, mais une deuxième source à tenir à jour pour une équipe de deux développeurs backend.
- Spring REST Docs : la documentation vient des tests, donc toujours exacte, mais elle ne produit pas de description OpenAPI exploitable par le front sans outil supplémentaire, et pas de page pour essayer les routes.
- Chemins par défaut de springdoc (`/v3/api-docs`, `/swagger-ui`) : il aurait fallu ajouter des règles au proxy de recette.

## Conséquences

- Chaque nouvelle route apparaît seule dans la documentation. Un test vérifie que toutes les routes `/api/**` des contrôleurs y figurent.
- Les DTO Joueur et Organisateur apparaissent comme des schémas séparés : on voit directement qu'aucun objet Joueur ne contient la réponse attendue d'une étape (RG-16).
- Les annotations `@Operation` et `@ApiResponse` ajoutent un peu de bruit dans les contrôleurs. On s'en tient à un résumé et aux erreurs propres à la route.
- La structure de l'API est visible par toute personne qui atteint la recette. Pour un prototype sans données réelles, c'est acceptable ; en production la documentation est coupée.
- À chaque montée de version de Spring Boot, vérifier que la version de springdoc suit.
