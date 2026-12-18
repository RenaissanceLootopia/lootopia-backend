---
name: sprint
description: Préparer un nouveau sprint Lootopia de bout en bout (bilan du sprint précédent, report des tickets, choix du périmètre, tickets de décision, création des stories après validation en lot, page Confluence du sprint, CLAUDE.md). Utiliser /sprint pour lancer un sprint.
argument-hint: "[numéro ou thème du sprint]"
disable-model-invocation: true
---

# Préparer un sprint Lootopia

Prends `$ARGUMENTS` (numéro ou thème du sprint) et les précisions du développeur comme point de départ. Travaille en français, avec des phrases simples, sans emojis et sans tirets cadratins ou demi-cadratins nulle part (Jira, Confluence, fichiers).

Infos utiles :
- Jira : site `jasonngueguim.atlassian.net`, projet `LOOT`, cloudId `3c0de076-3f7f-415b-a26d-10e30590ddc5`. Champ sprint : `customfield_10020` (identifiant numérique). Types : Story, Tâche, Bug, Spike. Épics : LOOT-326 socle, LOOT-327 comptes, LOOT-328 Organisateur, LOOT-329 parcours Joueur, LOOT-369 industrialisation.
- Sprints Jira : tableau 2. Le connecteur Atlassian gère les sprints avec l'opération `manageJiraSprint` (actions `create`, `update`, `addIssues`, `start`, `close`, via `executeDestructive`) et les liste avec `listJiraBoardSprints` (via `executeRead`). `update` réécrit tout le sprint : renvoie toujours le nom, l'objectif et les dates. La clôture est définitive.
- Confluence : espace `LOOT`. « État de l'application » (2359298), « Routes de l'API » (2424834), « Modèle de données » (2424853), « Conventions » (589825). La page « Sprint 3 : création et publication de chasse » (2424872) sert de modèle de page de sprint.
- Numérotation : le label `sprint-N` suit la numérotation de l'équipe, qui ne correspond pas toujours au nom du sprint Jira (« LOOT Sprint 7 » portait `sprint-1`). Note les deux dans la page du sprint.

Ce skill enchaîne cinq étapes. Chaque écriture dans Jira, Confluence ou le dépôt attend un accord explicite du développeur, donné au point de validation indiqué.

## 1. Faire le point

1. Lis « État de l'application », la page du sprint en cours et le CLAUDE.md (sections Backlog Jira et « Pas encore planifié »). Lis le cahier des charges local `02-cahier-des-charges.md` s'il existe : exigences EF, règles RG, lots L1 à L7 et leurs dépendances, éléments reportés en J4. S'il est absent, préviens le développeur et appuie-toi sur Jira et Confluence.
2. Dans Jira, liste les tickets du sprint en cours (label `sprint-N` ou `sprint in openSprints()`) avec leur statut et leur responsable, puis les tickets sans sprint du projet (backlog), pour ne pas recréer ce qui existe.
3. Si `gh` est disponible, regarde les pull requests ouvertes des deux dépôts (`RenaissanceLootopia/lootopia-backend` et `lootopia-frontend`) : un ticket « En revue » avec une PR ouverte est presque fini.

## 2. Clôturer le sprint précédent

1. Présente un bilan court : tickets terminés, tickets en revue, tickets non commencés ou en cours. Pour chaque ticket non terminé, propose un sort : reporté au nouveau sprint (choix par défaut, l'équipe avance vite et reporte sans drame), renvoyé au backlog, ou abandonné.
2. Coche dans la page du sprint précédent les vérifications de recette réellement faites, et ajoute une section `## Bilan` : ce qui est livré, ce qui est reporté et pourquoi en une phrase, ce qu'on retient pour la suite.
3. Ces changements sont appliqués avec la création du sprint, après la validation de l'étape 4 : ajout du label `sprint-N+1` (on garde l'ancien label pour l'historique), clôture du sprint précédent s'il est encore actif (`manageJiraSprint`, action `close`) puis passage des tickets reportés au nouveau sprint.

## 3. Choisir le périmètre avec le développeur

1. Demande les dates du sprint (début et fin), la capacité (jours fériés, absences) et ce que le développeur veut y mettre. Ne suppose aucune durée.
2. Propose un objectif en une phrase, observable en recette (exemple : « Sur le web, un Joueur rejoint une chasse, valide ses étapes et gagne le badge »), et une liste de tickets tirée :
   - des tickets reportés ;
   - du prochain lot dans l'ordre du cahier des charges (un lot dépend du précédent) et de ce qui est noté « Pas encore planifié » dans CLAUDE.md ;
   - des tickets déjà au backlog qui servent l'objectif ;
   - des demandes du développeur.
3. Pour chaque fonctionnalité qui n'est pas décrite dans le cahier des charges, ou dont une règle reste à fixer, propose un ticket de décision (voir plus bas) au lieu d'une story qui inventerait la règle. La story de réalisation peut entrer dans le même sprint si elle dépend du ticket de décision, ou attendre le sprint suivant.
4. Respecte la forme des sprints précédents :
   - si le sprint ajoute ou change des routes, un premier ticket `[Back]` fixe le contrat d'API dès le premier jour, et les tickets front en dépendent ;
   - un ticket backend et un ticket frontend séparés par écran ou par route, sauf petite évolution partagée (`[Back + Front]`) ;
   - un ticket `[Front]` de revue de design et d'audit d'accessibilité des écrans du sprint ;
   - les tickets DevOps et socle utiles à l'objectif.
5. Présente la liste sous forme de tableau (titre, type, épic, exigences, dépendances) avec l'objectif, puis une répartition proposée entre Backend A, Backend B, Frontend A et Frontend B (design). Ajuste avec le développeur jusqu'à accord sur la liste. Les sprints sont volontairement ambitieux : signale seulement si la charge semble irréaliste.

### Tickets de décision

Un ticket de décision est un `Spike` dont le titre commence par `[Décision]` (par exemple `[Décision] Choisir le calcul du score d'une chasse`). Son but est que l'équipe tranche en réunion courte, pas qu'un développeur code. Description :

- `## Décision à prendre` : la question en une phrase, et pourquoi elle bloque (stories concernées).
- `## Ce qu'on sait déjà` : ce que disent le cahier des charges (EF, RG, éléments reportés en J4, questions Q-xx), les ADR et les décisions déjà prises par le développeur. Cite les sources.
- `## Questions guidées` : 4 à 8 questions numérotées, dans l'ordre où il faut les trancher. Pour chacune, 2 ou 3 options concrètes avec leur conséquence (travail, impact sur le joueur, données personnelles, mobile) et, quand c'est raisonnable, une option recommandée et pourquoi.
- `## Résultat attendu` : où la décision est écrite (nouvel ADR dans `docs/adr/` si elle est structurante, sinon nouvelles RG proposées et page Confluence), et les stories à créer ou compléter ensuite.
- `## Critères d'acceptation` : décision prise et notée, stories dépendantes mises à jour, mention de la décision dans « État de l'application » si elle change le périmètre.

## 4. Rédiger et valider les tickets en un lot

1. Rédige chaque story selon la structure de `/jira-story` (`.claude/skills/jira-story/SKILL.md`) : préfixe du titre, `## Besoin`, `## Contexte` (assez détaillé pour qu'un agent IA réalise la story sans autre source : état du code, routes, migrations, maquettes, hors périmètre), `## Critères d'acceptation` avec la mise à jour des pages Confluence concernées. Étiquettes `backend` / `frontend` / `devops` / `design` et `sprint-N`. Les tickets de décision suivent la structure ci-dessus.
2. Montre tout en une seule fois : d'abord le tableau récapitulatif, puis chaque ticket en entier, puis les tickets reportés et leur sort, puis le plan de la page Confluence. Indique les champs laissés vides (responsable, estimation).
3. Demande une validation explicite du lot. Après des corrections, montre seulement les tickets modifiés et redemande l'accord. Rien n'est écrit avant.

## 5. Créer le sprint

1. Cherche le sprint avec `listJiraBoardSprints` (tableau 2). S'il existe en état « future », complète-le avec `update` (nom, objectif, dates) ; sinon crée-le avec `create`. Garde son identifiant.
2. Crée les tickets un par un avec le connecteur Atlassian (découvre l'outil de création et son schéma courant) : type, épic parent, étiquettes, sprint. Si Jira renvoie une erreur ou un résultat ambigu, vérifie si le ticket existe avant de retenter. Puis crée les liens « Blocks » des dépendances, y compris vers les tickets de décision.
3. Applique le sort des tickets reportés (label et sprint).
4. Crée la page Confluence `Sprint N : thème`, au même endroit que la page du sprint précédent, sur le modèle de la page du Sprint 3 :
   - `## Objectif du sprint` : l'objectif, les dates, le nom du sprint Jira et le label, l'équipe, la capacité, le point de départ (lien vers « État de l'application ») ;
   - `## Périmètre` : lots et exigences couverts, puis tableau Ticket, Titre, Exigences, Dépend de (liens vers les tickets) ;
   - `## Décisions à prendre` : les tickets de décision et la date visée pour les trancher ;
   - `## Répartition proposée`, `## Ordre de réalisation` ;
   - `## Contrat API : proposition de départ` si le sprint ajoute des routes : route, usage, points à trancher ;
   - `## Hors périmètre` : ce qui est repoussé et vers quel lot ;
   - `## Vérifications de recette` : cases à cocher, chaque parcours avec ses tickets, plus la ligne sur les pages État de l'application, Routes de l'API et Modèle de données.
5. Mets à jour le CLAUDE.md du dépôt (section Backlog Jira : nouveau sprint, dates, label, plage de tickets ; « Pas encore planifié » allégé de ce qui entre dans le sprint). Fais de même dans `lootopia-frontend` si son CLAUDE.md a la même section. Ce changement passe par une branche partie de `develop` (`feature/LOOT-xxx/sprint-n`, avec la clé d'une tâche du sprint), un commit `docs: planifier le sprint N LOOT-xxx` au nom du développeur, sans mention de Claude, et une pull request vers `develop`.
6. Démarre le sprint avec `start` (en renvoyant nom, objectif et dates) une fois tous les tickets dedans, si sa date de début est arrivée.
7. Termine par un résumé : lien de la page du sprint, clés des tickets créés, tickets reportés, ce qui reste à faire (assigner les tickets).

Si le connecteur Atlassian n'est pas disponible, livre les brouillons et la page en texte et indique le blocage. S'il demande une authentification, le développeur peut sélectionner `atlassian` dans `/mcp`.
