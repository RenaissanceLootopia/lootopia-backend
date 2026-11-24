# ADR-001 : Stack backend

Statut : Accepté
Date : 24/11/2026

## Contexte

Le prototype doit être reproductible (une autre équipe l'installe en moins de 30 minutes, ENF-013), testé (ENF-014) et déployable par lien (CR-07). L'équipe connaît Java et Spring.

## Décision

- Spring Boot 4, Java 21, Maven (wrapper inclus).
- PostgreSQL, en local via docker compose.
- Schéma géré par migrations Flyway, jamais par ddl-auto.
- Spring Security en mode stateless, authentification par jetons (voir ADR-002).
- Tests d'intégration sur un vrai PostgreSQL avec Testcontainers.
- Configuration sensible uniquement par variables d'environnement, un .env.example documente la liste.
- Organisation du code par fonctionnalité (auth, hunt, participation, audit...) plutôt que par couche technique, pour que chaque story touche un seul dossier autant que possible.
- Routes : /api/auth/** publiques, /api/organizer/** réservées au rôle ORGANISATEUR, /api/hunts et /api/participations réservées au rôle JOUEUR.

## Conséquences

- Docker est nécessaire pour lancer la base et les tests en local.
- Chaque changement de schéma passe par un nouveau fichier de migration, on ne modifie jamais une migration déjà fusionnée.
