# Décisions d'architecture (ADR)

Chaque décision structurante du projet est notée ici, avec son contexte et ses conséquences, pour qu'on sache plus tard pourquoi les choses sont comme elles sont.

Une décision ne se modifie pas après coup : si on change d'avis, on écrit un nouvel ADR qui remplace l'ancien, et on passe l'ancien au statut "Remplacé par ADR-xxx".

| ADR | Titre | Statut |
|---|---|---|
| [ADR-001](0001-stack-backend.md) | Stack backend | Accepté |
| [ADR-002](0002-authentification-jetons.md) | Authentification par jetons | Accepté |
| [ADR-003](0003-format-des-erreurs.md) | Format des erreurs de l'API | Accepté |
| [ADR-004](0004-stack-frontend.md) | Stack frontend | Accepté |
| [ADR-005](0005-ci-sans-blocage-de-fusion.md) | CI sans blocage de la fusion | Remplacé par ADR-011 |
| [ADR-006](0006-versionnement-semantique.md) | Versionnement sémantique et livraisons | Accepté |
| [ADR-007](0007-jwt-resource-server.md) | Jetons d'accès avec le Resource Server de Spring Security | Accepté |
| [ADR-008](0008-recette-serveur-ecole.md) | Recette sur le serveur de l'école | Retenu pour la recette |
| [ADR-009](0009-documentation-openapi.md) | Documentation interactive de l'API avec springdoc-openapi | Accepté |
| [ADR-010](0010-controle-du-contrat-openapi.md) | Publication du contrat OpenAPI et contrôle des ruptures en CI | Accepté |
| [ADR-011](0011-depots-publics-et-fusion-bloquee.md) | Dépôts publics et fusion bloquée quand la CI échoue | Accepté |
| [ADR-012](0012-ci-commune.md) | Contrôles de CI communs dans le dépôt lootopia-ci | Accepté |

Modèle pour un nouvel ADR : copier un fichier existant et garder les sections Contexte, Décision, Conséquences.
