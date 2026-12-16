---
name: story
description: Réaliser une story Jira du projet Lootopia de bout en bout (lecture du ticket et de Confluence, branche, code, tests, commits au nom du développeur, pull request, mise à jour de Confluence et de Jira). À utiliser quand un développeur dit "/story LOOT-xxx", "on attaque LOOT-xxx" ou "je prends la story ...".
argument-hint: LOOT-xxx
---

# Travailler sur une story Lootopia

Tu aides un membre de l'équipe Lootopia à réaliser la story passée en argument (par exemple `LOOT-332`). Si aucune clé n'est donnée, demande-la avant toute chose.

Infos utiles :
- Jira : site `jasonngueguim.atlassian.net`, projet `LOOT` (cloudId `3c0de076-3f7f-415b-a26d-10e30590ddc5`).
- Confluence : espace `LOOT` sur le même site. Pages de référence : « État de l'application » (2359298), « Routes de l'API » (2424834), « Modèle de données » (2424853), « Conventions » (589825), et la page du sprint en cours (par exemple « Sprint 3 : création et publication de chasse », 2424872).
- Dépôts GitHub : `RenaissanceLootopia/lootopia-backend` et `RenaissanceLootopia/lootopia-frontend`. Le CLAUDE.md du dépôt courant donne la stack et les conventions.

Règles qui valent pour toute la story :
- Jamais de tiret cadratin (—) ni de tiret demi-cadratin (–), nulle part : code, commentaires, commits, pull request, Jira, Confluence. Utilise une virgule, deux-points, des parenthèses ou une nouvelle phrase.
- Tout ce que l'équipe lit est en français, dans un langage simple et direct. Pas d'emojis, pas de gras partout, pas de formules du genre "Cette PR introduit une refonte robuste et complète".
- Tu ne t'attribues jamais le travail : pas de ligne `Co-Authored-By: Claude`, pas de "Generated with Claude Code", ni dans les commits ni dans la pull request. Les commits sont faits au nom du développeur, avec sa configuration git.

## 1. Comprendre la story

1. Lis le ticket Jira (résumé, description, critères d'acceptation, epic parent, tickets liés). Note les références EF-xxx et RG-xx.
2. Lis les pages Confluence utiles de l'espace LOOT : d'abord « État de l'application », pour savoir ce qui existe vraiment sur `develop`, puis la page du sprint en cours (ordre de réalisation, contrat d'API), « Routes de l'API », « Modèle de données », les conventions et les ADR liés au sujet. Les règles RG-xx sont dans le cahier des charges local ; à défaut, le ticket les cite.
3. Fais le ménage des pull requests en revue, sans demander : cherche la mention « en revue, PR » dans « État de l'application », « Routes de l'API » et « Modèle de données ». Pour chacune, regarde l'état de la PR (`gh pr view <n> --repo RenaissanceLootopia/lootopia-<backend|frontend> --json state,mergedAt`). Fusionnée : retire la mention, l'élément est livré. Fermée sans fusion : retire ce qu'elle avait ajouté et signale-le au développeur. Encore ouverte : ne touche à rien. Mets à jour la date en haut de « État de l'application » si tu as changé quelque chose.
4. Si Confluence n'est pas accessible, rabats-toi sur le CLAUDE.md, `docs/` dans le dépôt et le cahier des charges local s'il existe, et préviens le développeur.
5. Vérifie que les stories dont celle-ci dépend sont faites. Si ce n'est pas le cas, dis-le avant de continuer.
6. Résume au développeur en quelques lignes ce que tu as compris et comment tu comptes t'y prendre. Pose tes questions s'il reste une vraie ambiguïté, sinon avance.

## 2. Préparer la branche

1. Vérifie qu'il n'y a pas de modifications en cours non commitées. S'il y en a, demande quoi en faire, ne les écrase pas.
2. Le dépôt suit git flow : `main` ne reçoit que des livraisons, tout le travail part de `develop`. Pars d'un `develop` à jour : `git checkout develop && git pull`.
3. Crée la branche selon le type de ticket :
   - story ou tâche : `feature/LOOT-xxx/description-courte`, par exemple `feature/LOOT-332/inscription` ;
   - bug : `fix/LOOT-xxx/description-courte`, par exemple `fix/LOOT-340/token-expire`.
   La description est en minuscules, mots séparés par des tirets simples, sans accents.
4. Passe le ticket Jira au statut "En cours" (cherche la transition avec getTransitionsForJiraIssue) et assigne-le au développeur s'il ne l'est pas.

## 3. Coder

- Respecte les ADR et l'organisation existante du code. Si tu dois prendre une décision structurante qui n'est couverte par aucun ADR (nouvelle dépendance importante, changement de format d'API, nouveau composant d'architecture), arrête-toi et propose-la au développeur avant de l'appliquer.
- Fais ce que demande la story, pas plus. Si tu repères autre chose à corriger, note-le pour la fin au lieu de l'élargir.
- Noms dans le code en anglais (classes, méthodes, variables, tables). Commentaires, messages d'erreur et textes d'interface en français.

### Documenter le code, juste ce qu'il faut

- Un commentaire explique le pourquoi, pas le quoi. Si le code se lit tout seul, pas de commentaire.
- Commente les règles métier en citant la règle : `// RG-11 : 5 réponses fausses en 60 s bloquent l'étape pendant 60 s`.
- Commente les choix qui surprendraient un lecteur (contournement, contrainte d'un outil, cas limite).
- Javadoc ou JSDoc seulement sur les méthodes publiques des services, quand le nom ne suffit pas. Une ou deux phrases, pas de paraphrase des paramètres.
- Jamais de commentaire qui raconte l'historique ("ajouté pour la story X", "avant on faisait...") : c'est le rôle de git.

## 4. Tester

- Chaque critère d'acceptation de la story a au moins un test. Le test cite chaque exigence qu'il vérifie (EF, RG, ENF) au format exact `EF-001`, `RG-01`, `ENF-001` : une citation compte comme preuve de couverture dans la matrice de traçabilité, donc ne cite que ce que le test vérifie vraiment.
  - backend : dans la Javadoc de la méthode de test, un commentaire dans le test ou le nom d'un cas paramétré, plutôt que dans la Javadoc de la classe ;
  - frontend : dans le titre du `it`, ou du `describe` si tout le bloc la vérifie.
- Lance la matrice avant de commiter et vérifie que les exigences de la story y apparaissent et qu'aucun identifiant n'est signalé mal formé : `node scripts/traceability.mjs scan --repo backend src/test` (backend) ou `npm run tracabilite` (frontend).
- Backend : tests d'intégration sur les routes (codes HTTP, corps de réponse, refus 400/403/409/429), tests unitaires pour la logique pure. Pour les droits, teste toujours le cas "mauvais rôle" et "pas le propriétaire".
- Frontend : tests des comportements visibles (messages d'erreur, redirections, états désactivés), pas des détails d'implémentation.
- Lance toute la suite avant de commiter :
  - backend : `./mvnw verify`
  - frontend : lint, vérification des types, tests et build (voir les scripts du package.json)
- Si quelque chose échoue, corrige. Ne désactive jamais un test pour faire passer la suite. Si un échec n'a rien à voir avec la story, dis-le au développeur.

## 5. Commiter

- Peu de commits : idéalement un seul par story, deux ou trois au maximum s'il y a des étapes vraiment distinctes (par exemple la migration, puis la fonctionnalité). Pas de commits "fix typo", "wip" : regroupe avant de pousser.
- Message en français, au présent, au format `type(portée): description LOOT-xxx`. La portée est facultative. Exemple : `feat(auth): inscrire un utilisateur LOOT-332`. Types autorisés : `feat`, `fix`, `perf`, `refactor`, `docs`, `test`, `style`, `build`, `ci`, `chore`. Signale une incompatibilité par `!` après le type ou la portée, ou par un pied de page `BREAKING CHANGE:` après une ligne vide.
- Le commit est fait avec l'identité git du développeur. Vérifie que `git config user.name` et `git config user.email` sont renseignés, sinon demande-lui de les configurer. N'utilise pas `--author`, et n'ajoute aucune ligne Co-Authored-By.
- Avant de commiter, vérifie qu'aucun tiret cadratin ou demi-cadratin ne s'est glissé dans les fichiers modifiés : `git diff --cached | grep -n "[—–]"` ne doit rien renvoyer.
- Vérifie aussi qu'aucun secret ni fichier local (.env, settings.local.json, .idea) n'est dans le commit.

## 6. Ouvrir la pull request

1. Montre au développeur le titre et la description prévus, et attends son accord avant de pousser.
2. Pousse la branche, puis crée la pull request vers `develop` avec `gh pr create --base develop`. Jamais vers `main` : le passage de `develop` à `main` se fait lors d'une livraison.
3. Donne au titre le même format que le commit. En cas de squash, conserve le titre et, si nécessaire, le pied de page `BREAKING CHANGE:` dans le message final.
4. Description courte et factuelle, sur ce modèle :

```
Story : https://jasonngueguim.atlassian.net/browse/LOOT-xxx

Ce qui change
- deux à cinq puces, concrètes

Comment tester
- les étapes pour vérifier à la main, ou la commande de test

Points d'attention
- ce que le relecteur doit regarder de près, ou "Rien de particulier"
```

Pas de section "Résumé" qui répète le titre, pas de liste de fichiers modifiés, pas d'emojis, pas de signature Claude.

## 7. Documenter sur Confluence

Fais cette étape juste après l'ouverture de la pull request, sans attendre sa fusion ni une demande du développeur. Tout ce que tu ajoutes ou modifies porte la mention « en revue, PR backend #n » (ou « PR frontend #n »), avec le lien. Le ménage du point 3 de l'étape 1 retire ces mentions une fois la PR fusionnée : personne n'a à revenir sur la page à la main.

Mets à jour Confluence seulement quand la story change quelque chose que l'équipe doit connaître sans lire le code :
- ce qui est désormais livré (route, table, écran, événement du journal, commande) : page « État de l'application », section concernée, et date de mise à jour en haut de page ;
- nouvelle route ou route modifiée : page « Routes de l'API » (méthode, chemin, rôle requis, corps, codes de réponse, règles) ;
- nouvelle table ou colonne : page « Modèle de données » (et numéro de la dernière migration) ;
- décision structurante validée avec le développeur : nouvelle page ADR (Contexte, Décision, Alternatives écartées, Conséquences) et ligne dans l'index des ADR ;
- nouvelle commande, variable d'environnement ou étape d'installation : README du dépôt, et mention dans « État de l'application » ;
- écart avec la page du sprint (contrat d'API modifié, choix différent) : le noter sur la page du sprint et dans le ticket concerné.

N'y recopie pas le code. Écris comme pour un collègue, ou l'agent IA d'un collègue, qui arrive sur le projet sans autre contexte. Sans mention « en revue », un élément est considéré comme fusionné sur `develop`. Si rien n'est à documenter, ne crée rien.

## 8. Clôturer

1. Ajoute un commentaire sur le ticket Jira avec le lien de la pull request et, si besoin, ce qui reste à faire.
2. Passe le ticket au statut "Revue".
3. Fais au développeur un résumé de trois ou quatre lignes : ce qui est fait, ce qui est testé, les pages Confluence touchées, ce que tu as remarqué hors périmètre.
