# Lootopia, backend

Prototype de chasse au trésor par étapes pour le client Out of Cache (projet fil rouge M2, équipe de 4 : 2 backend, 2 frontend dont une personne qui assure aussi le design). Un Organisateur crée et publie une chasse, un Joueur la rejoint, valide les étapes une à une et gagne un badge.

## Avant toute tâche

Lire la page Confluence « État de l'application » (espace LOOT, page 2359298). Elle décrit ce qui fonctionne réellement sur `develop` dans les deux dépôts (un élément marqué « en revue, PR » attend la fusion de sa pull request), ce qui n'existe pas encore et les pièges connus. Ce fichier ne donne que les repères stables ; l'état du projet vit dans Confluence et le travail en cours dans Jira.

## Dépôts

- lootopia-backend (ce dépôt) : Spring Boot 4, Java 21, PostgreSQL, Flyway, Testcontainers. GitHub : RenaissanceLootopia/lootopia-backend.
- lootopia-frontend : React + TypeScript (Vite), React Router, TanStack Query. GitHub : RenaissanceLootopia/lootopia-frontend.
- Une application mobile Expo pour le Joueur viendra plus tard (lot L5).

## Où trouver quoi

- Cahier des charges : `02-cahier-des-charges.md` à la racine. Il est volontairement ignoré par git (comme les .docx du sujet), il n'existe qu'en local. C'est la source de vérité pour les EF-xxx (exigences), RG-xx (règles de gestion), ENF-xxx et CR-xx. S'il est absent, les tickets Jira citent les EF et RG utiles.
- Décisions d'architecture : `docs/adr/`. Lire l'index avant de proposer un changement structurant, et écrire un nouvel ADR plutôt que modifier un ancien.
- Backlog : Jira, projet LOOT sur jasonngueguim.atlassian.net (tableau 2).
- Documentation d'équipe : Confluence, espace LOOT sur le même site. Pages de référence :
  - « État de l'application » (2359298) : ce qui est livré, à tenir à jour par chaque story.
  - « Routes de l'API » (2424834) : méthode, chemin, rôle, corps, codes de réponse.
  - « Modèle de données » (2424853) : tables livrées par les migrations Flyway.
  - « Conventions » (589825) : commits, pull requests, livraisons.
  - « Architecture du prototype et recette sur le serveur de l'école » (557116) : topologie, ADR-008, règles des prochains lots.
  - Une page par sprint, par exemple « Sprint 4 : parcours Joueur, étape chronométrée et recette » (3473434) : objectif, ordre de réalisation, décisions à prendre, contrat d'API, recette.

## Backlog Jira

Epics :
- LOOT-326 Socle technique
- LOOT-327 Comptes et session (lot L1)
- LOOT-328 Création et publication de chasse, Organisateur (lot L2)
- LOOT-329 Parcours Joueur (lot L3)
- LOOT-369 Industrialisation (qualité, CI/CD, observabilité, recette)

Les tickets ont des labels `backend` / `frontend` / `devops` / `design` et `sprint-N`. Le titre commence par [Back], [Front], [Back + Front] ou [DevOps], ou par [Décision] pour un Spike à trancher en équipe.

- Sprint Jira « LOOT Sprint 7 » (24/11 au 27/11/2026, label `sprint-1`) : comptes et session web, LOOT-330 à LOOT-337, plus LOOT-351 à LOOT-354 (thème, versionnement, maquettes, spike de déploiement). Terminé.
- Sprint Jira « LOOT Sprint 3 » (15/12 au 18/12/2026, label `sprint-3`) : création et publication de chasse par l'Organisateur, catalogue Joueur. LOOT-355 à LOOT-368, LOOT-370 à LOOT-372, LOOT-384 à LOOT-386. Terminé.
- Sprint Jira « LOOT Sprint 4 » (18/12/2026 au 15/01/2027, label `sprint-4`) : parcours Joueur web (détail, rejoindre, étapes, badge), étape chronométrée, suivi Organisateur, purge du journal, recette sur le serveur de l'école. LOOT-388 à LOOT-410, plus LOOT-373, LOOT-380 et LOOT-383. Les Spikes `[Décision]` (LOOT-389 à LOOT-392) se tranchent en équipe avec leurs questions guidées avant les stories qui en dépendent.
- Les tickets LOOT-338 à LOOT-350 (ancien sprint 2) et LOOT-349, LOOT-51, LOOT-79, LOOT-82 ont été supprimés. S'ils sont cités dans un commit ou une page, ne pas les chercher.
- Pas encore planifié : L5 (mobile), L6 (profil, suppression de compte, aperçu, clôture, mes badges), L7 (QR code), et la réalisation de ce que choisiront les tickets de décision du sprint 4 (score, nouveaux types d'étape, fonctionnalités d'engagement).

## Conventions

- Les messages de commit et les titres de PR suivent Conventional Commits et se terminent par la clé Jira, par exemple `feat(auth): ajouter la connexion LOOT-352`. Marquer une incompatibilité avec `!` dans le titre ou un pied de page `BREAKING CHANGE:`. Les règles de livraison sont décrites dans [ADR-006](docs/adr/0006-versionnement-semantique.md).
- Le contrôle de ces titres et la publication des versions vivent dans le dépôt commun RenaissanceLootopia/lootopia-ci (actions `conventions` et `release`, ADR-012), appelé par les deux dépôts avec un tag figé. Une correction s'y fait une fois, puis chaque dépôt passe au nouveau tag. Seul `.release/version.mjs` reste ici.

Pour réaliser une story, utiliser le skill `/story LOOT-xxx` (`.claude/skills/story/SKILL.md`). Il décrit tout le déroulé : Confluence, branche, tests, commits, pull request, documentation. Pour créer une story, utiliser `/jira-story`. Pour préparer un sprint (bilan du précédent, périmètre, tickets de décision, création des tickets, page du sprint), utiliser `/sprint`.

- Les commits et pull requests sont au nom du développeur, sans aucune mention de Claude (réglé dans `.claude/settings.json`).
- Jamais de tiret cadratin ni demi-cadratin dans le code, les commits, les PR, Jira ou Confluence.

- Tout le contenu destiné à l'équipe (tickets, docs, messages d'erreur, interface) est en français.
- Les branches de travail partent de `develop` et suivent le format `feature/LOOT-xxx/description-courte` pour une story ou une tâche, et `fix/LOOT-xxx/description-courte` pour un bug. Les pull requests des tickets visent `develop`. Les livraisons passent par une PR de `develop` vers `main`.
- Chaque exigence vérifiée par un test y est citée au format exact `EF-001`, `RG-01` ou `ENF-001` (trois chiffres pour EF et ENF, deux pour RG), au plus près du test : Javadoc de la méthode, commentaire dans le test ou nom d'un cas paramétré, plutôt que Javadoc de la classe. Chaque nouvelle règle métier implémentée cite ainsi son RG. Ces citations alimentent la matrice de traçabilité (`node scripts/traceability.mjs scan --repo backend src/test`, page Confluence « Traçabilité des exigences ») ; détail dans « Conventions ».
- La réponse attendue d'une étape ne doit jamais sortir dans une réponse destinée au Joueur (RG-16). Les DTO Joueur et Organisateur sont séparés.
- Aucun secret dans le dépôt, configuration par variables d'environnement.
- Une story qui ajoute ou modifie une route, une table, un écran ou un événement du journal met à jour les pages Confluence concernées (« État de l'application », « Routes de l'API », « Modèle de données »). La mise à jour se fait dès l'ouverture de la pull request, avec la mention « en revue, PR backend #n » ; le skill `/story` retire ces mentions au début de la story suivante, une fois la PR fusionnée. Sans cette mention, un élément décrit dans Confluence est fusionné sur `develop`.
