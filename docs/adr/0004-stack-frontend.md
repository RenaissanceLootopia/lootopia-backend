# ADR-004 : Stack frontend

Statut : Accepté
Date : 24/11/2026

## Contexte

Le site web couvre le Joueur et l'Organisateur, doit être responsive (360 px, ENF-004) et accessible (ENF-006). Une application mobile Expo (React Native) viendra pour le Joueur. Le dépôt front est lootopia-frontend.

## Décision

- React + TypeScript, projet créé avec Vite.
- React Router pour la navigation, TanStack Query pour les appels API et le cache.
- Un client HTTP unique qui gère le jeton d'accès et le refresh automatique (voir ADR-002).
- Une fonction unique qui traduit les erreurs RFC 9457 en messages (voir ADR-003).
- ESLint + Prettier, CI GitHub Actions avec lint, vérification des types et build.
- Interface entièrement en français.
- Pas de bibliothèque de composants lourde imposée au départ. Si l'équipe en veut une, elle doit être accessible par défaut (par exemple Radix ou Mantine), et la décision fera l'objet d'un ADR.

## Conséquences

- React et TypeScript permettent de partager des types et une partie de la logique avec l'application mobile Expo plus tard.
- Le front ne garde aucun état de progression : il redemande toujours la participation à l'API (RG-12).
