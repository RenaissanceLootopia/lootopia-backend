# Lootopia, backend

Prototype de chasse au trésor par étapes pour le client Out of Cache (projet fil rouge M2, équipe de 4). Un Organisateur crée et publie une chasse, un Joueur la rejoint, valide les étapes une à une et gagne un badge.

## Dépôts

- lootopia-backend (ce dépôt) : Spring Boot 4, Java 21, PostgreSQL, Flyway. GitHub : RenaissanceLootopia/lootopia-backend.
- lootopia-frontend : React + TypeScript (Vite).
- Une application mobile Expo pour le Joueur viendra plus tard (lot L5).

## Où trouver quoi

- Cahier des charges : `02-cahier-des-charges.md` à la racine. Il est volontairement ignoré par git (comme les .docx du sujet), il n'existe qu'en local. C'est la source de vérité pour les EF-xxx (exigences), RG-xx (règles de gestion), ENF-xxx et CR-xx.
- Décisions d'architecture : `docs/adr/`. Lire l'index avant de proposer un changement structurant, et écrire un nouvel ADR plutôt que modifier un ancien.
- Backlog : Jira, projet LOOT sur jasonngueguim.atlassian.net.

## Backlog Jira

Epics :
- LOOT-326 Socle technique
- LOOT-327 Comptes et session (lot L1)
- LOOT-328 Création et publication de chasse, Organisateur (lot L2)
- LOOT-329 Parcours Joueur (lot L3)

Les stories ont des labels `backend` / `frontend` / `devops` et `sprint-1` / `sprint-2`. Le titre commence par [Back], [Front] ou [Back + Front].
Sprint 1 (24/11 au 27/11/2026) : LOOT-330 à LOOT-337. Sprint 2 (30/11 au 11/12/2026) : LOOT-338 à LOOT-350.
Pas encore planifié : L4 (suivi Organisateur EF-018, purge du journal EF-031), L5 (mobile), L6 (profil, suppression de compte, aperçu, clôture, mes badges), L7 (QR code).

## Conventions

Pour réaliser une story, utiliser le skill `/story LOOT-xxx` (`.claude/skills/story/SKILL.md`). Il décrit tout le déroulé : Confluence, branche, tests, commits, pull request, documentation.

- Les commits et pull requests sont au nom du développeur, sans aucune mention de Claude (réglé dans `.claude/settings.json`).
- Jamais de tiret cadratin ni demi-cadratin dans le code, les commits, les PR, Jira ou Confluence.

- Tout le contenu destiné à l'équipe (tickets, docs, messages d'erreur, interface) est en français.
- Git flow : les branches partent de `develop` et s'appellent `feature/LOOT-xxx/description-courte` (story, tâche) ou `fix/LOOT-xxx/description-courte` (bug). Les pull requests visent `develop` ; `main` ne reçoit que des livraisons. Message de commit et titre de PR commencent par la clé Jira.
- Chaque nouvelle règle métier implémentée cite son RG-xx dans le test qui la vérifie.
- La réponse attendue d'une étape ne doit jamais sortir dans une réponse destinée au Joueur (RG-16). Les DTO Joueur et Organisateur sont séparés.
- Aucun secret dans le dépôt, configuration par variables d'environnement.
