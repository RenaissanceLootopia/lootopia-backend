---
name: jira-story
description: Prépare une Story Jira pour Lootopia à partir d'une demande, puis la crée dans LOOT après validation du brouillon. Utiliser /jira-story pour une nouvelle fonctionnalité ou un nouveau besoin utilisateur.
argument-hint: "[besoin à transformer en story]"
disable-model-invocation: true
---

# Créer une Story Jira Lootopia

Prends `$ARGUMENTS` et les précisions du développeur comme point de départ. Travaille en français, avec des phrases simples et sans tirets cadratins ou demi-cadratins. Ce skill crée des Stories. Le skill `/story LOOT-xxx` sert à réaliser une story existante.

## Préparer le brouillon

1. Utilise le connecteur MCP Atlassian sur `jasonngueguim.atlassian.net`, projet `LOOT`. Recherche les tickets proches et vérifie l'épic parent proposé. Si un ticket couvre déjà le même besoin, montre sa clé et explique le chevauchement. Prépare une nouvelle Story seulement si le développeur confirme un besoin différent.
2. Déduis le périmètre à partir de la demande. Pose une ou deux questions ciblées seulement si le besoin, le résultat attendu ou le périmètre reste ambigu. Si la demande correspond à un Bug, une Tâche ou un Spike, explique la différence et demande si le développeur souhaite la reformuler en Story.
3. Rédige le titre avec le préfixe `[Back]`, `[Front]` ou `[Back + Front]` et un verbe d'action. Ajoute les étiquettes `backend` et/ou `frontend` selon le périmètre.
4. Présente le brouillon entier avec le projet, le type Story, le titre, la description, les étiquettes et les valeurs proposées pour l'épic, le sprint et le responsable. Indique explicitement quand un champ facultatif reste vide. Si le sprint est demandé, résous son identifiant dans Jira. Pour « ce sprint », vérifie le sprint actif du projet. Si plusieurs sprints conviennent, demande lequel utiliser. Renseigne un responsable uniquement si le développeur le demande et que son compte Jira est identifié.

Structure de la description :

- `## Besoin` avec une phrase « En tant que …, je veux … afin de … ».
- `## Contexte` avec les contraintes et les références Confluence, Jira ou EF/RG utiles quand elles sont fournies ou vérifiées.
- `## Critères d'acceptation` avec des résultats observables. Ajoute les cas d'erreur lorsqu'ils font partie du besoin. Garde les hypothèses dans les questions. N'impose pas un nom de champ, un format de donnée ou une règle métier qui n'a pas été convenu.

## Valider et créer

1. Demande une validation explicite du brouillon. Attends la réponse avant toute écriture dans Jira. Après une correction, montre la version modifiée et fais-la valider.
2. Après accord, découvre l'outil de création Jira du connecteur et utilise son schéma courant. Crée une seule Story dans le projet `LOOT` avec le contenu approuvé. Ajoute uniquement les champs convenus et vérifie les valeurs requises via les métadonnées Jira si nécessaire.
3. Si Jira renvoie une erreur ou un résultat ambigu après l'envoi, vérifie si la story existe déjà avant de retenter. Après création, confirme la clé, le titre et le lien. Vérifie l'épic et le sprint si ces champs étaient demandés.
4. Si le connecteur n'est pas disponible, livre le brouillon et indique le blocage. Si Atlassian demande une authentification, indique que le développeur peut sélectionner `atlassian` dans `/mcp` dans Claude Code.
