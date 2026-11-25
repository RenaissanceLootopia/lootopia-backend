# ADR-008 : recette sur le serveur de l'école

Statut : retenu pour la recette, validation sur le serveur dans LOOT-349.

## Contexte

Le serveur de l'école sera utilisé pour la recette de Lootopia. L'école a confirmé la possibilité d'utiliser Docker Compose, de rendre la démo accessible à l'encadrant depuis l'extérieur du campus, de disposer d'un nom DNS et de HTTPS, et de tirer des images d'un registre privé. L'adresse, le système et ses ressources, la voie d'accès exacte (publique ou VPN) et la gestion du certificat restent à relever lors de la mise en place.

## Décision

Faire tourner le frontend statique, l'API Spring Boot et PostgreSQL sur un hôte avec Docker Compose. L'entrée HTTPS sert le site et transmet `/api/*` vers l'API sous la même origine. PostgreSQL utilise un volume persistant et reste sur le réseau interne des conteneurs avec l'API. Le contrat de session de l'ADR-002 et la validation des jetons décrite dans l'ADR-007 continuent à s'appliquer.

Partir des versions GitHub des deux dépôts. Publier dans un registre privé une image pour chaque version du frontend et du backend, puis consigner les deux références exactes dans la configuration de recette. Le serveur tire les images avec un compte en lecture seule. Les secrets et les identifiants de registre restent sur le serveur et hors des dépôts.

Déployer d'abord manuellement. Avant chaque mise à jour, relever les versions en place et sauvegarder PostgreSQL. Démarrer les images cibles, laisser Flyway appliquer les migrations, puis vérifier le site, le passage par `/api` et le parcours disponible. Automatiser la publication d'images et la livraison dans LOOT-349 et LOOT-79 après cette première validation. Si le workflow de release publie via `GITHUB_TOKEN`, ajouter la construction des images à ce workflow ou appeler un workflow réutilisable. Le jeton ne déclenche pas un second workflow sur un événement de publication ordinaire. [Déclenchement des workflows GitHub Actions](https://docs.github.com/en/actions/how-tos/writing-workflows/choosing-when-your-workflow-runs/triggering-a-workflow).

## Alternatives

- Services installés directement sur Linux. Ils restent une solution de repli si les conteneurs deviennent indisponibles. Ils demandent de maintenir séparément le runtime Java, le serveur web et PostgreSQL.
- Hébergeurs séparés du diagramme 03. Ils restent une piste de secours si le serveur ne permet finalement pas l'accès à la démo. La coordination des services et des domaines serait à refaire.

## Conséquences

Pour revenir en arrière sans migration incompatible, redéployer les deux références d'images précédentes. Si le schéma a changé de façon incompatible, valider un correctif en avant ou restaurer une sauvegarde dans un environnement isolé avant de décider d'un retour arrière. Une restauration avant migration peut perdre les écritures plus récentes. LOOT-82 porte la procédure et LOOT-349 sa validation sur la recette.

Le prototype local sous `deploy/spike` vérifie les trois services et le routage de même origine. Les vérifications propres à l'école portent sur DNS, HTTPS, l'accès réel de l'encadrant, le registre privé et le comportement des sauvegardes sur le serveur.
