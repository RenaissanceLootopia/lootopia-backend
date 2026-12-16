# ADR-005 : CI sans blocage de la fusion

Statut : Remplacé par [ADR-011](0011-depots-publics-et-fusion-bloquee.md)
Date : 24/11/2026

## Contexte

ENF-015 demande que la CI tourne sur chaque merge request et que la fusion soit impossible si elle échoue. Sur GitHub, bloquer la fusion passe par la protection de branche (ou les rulesets), qui n'est pas disponible sur un dépôt privé avec le plan gratuit. L'équipe veut garder le dépôt privé.

## Décision

- Le dépôt reste privé, sans protection de branche.
- La CI GitHub Actions lance `./mvnw verify` sur chaque pull request vers main et sur chaque push sur main.
- On ne fusionne pas une pull request dont la CI est rouge. C'est une règle d'équipe, GitHub ne l'impose pas.

## Alternatives écartées

- Passer le dépôt en public : refusé par l'équipe.
- Prendre GitHub Pro ou Team pour l'organisation : payant, pas justifié pour un prototype.

## Conséquences

- ENF-015 n'est rempli qu'en partie : la CI tourne sur chaque pull request, mais une fusion reste techniquement possible si elle échoue. L'historique de la CI permet de vérifier après coup que la règle a été respectée.
- Si le dépôt passe en public ou si l'organisation change de plan, il suffit d'activer la protection de branche sur main avec la vérification "Build et tests" obligatoire, et d'écrire un ADR qui remplace celui-ci.
