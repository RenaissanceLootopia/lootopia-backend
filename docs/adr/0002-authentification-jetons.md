# ADR-002 : Authentification par jetons

Statut : Accepté
Date : 24/11/2026

## Contexte

Le cahier des charges (RG-24) demande un jeton d'accès de 15 minutes et un jeton de rafraîchissement de 7 jours, renouvelé à chaque usage et révocable à la déconnexion et à la suppression du compte. Deux clients consomment l'API : le site React et, plus tard, une application mobile Expo. Le front et l'API seront probablement hébergés sur deux domaines différents en recette.

## Décision

- Jeton d'accès : JWT signé en HS256, contient l'id utilisateur (sub) et le rôle. Clé dans la variable JWT_SECRET. Non stocké en base.
- Jeton de rafraîchissement : valeur aléatoire opaque (32 octets minimum). Seul son hash SHA-256 est stocké en base, avec l'utilisateur, l'expiration et la date de révocation.
- Rotation : chaque refresh révoque l'ancien jeton et en émet un nouveau. Un jeton déjà utilisé est refusé.
- Les deux jetons sont renvoyés dans le corps des réponses de /api/auth/login et /api/auth/refresh. Le web et le mobile fonctionnent pareil.
- Côté web : jeton d'accès gardé en mémoire, jeton de rafraîchissement dans le localStorage. Côté mobile : stockage sécurisé (expo-secure-store).

## Alternatives écartées

- Cookie httpOnly pour le jeton de rafraîchissement : plus sûr contre le XSS, mais avec un front et une API sur des domaines différents il faut SameSite=None, et certains navigateurs (Safari) bloquent ces cookies tiers. Trop de risques de session qui casse le jour de la démo pour un prototype. À reconsidérer si front et API passent sous le même domaine.
- Session serveur classique : ne convient pas bien au client mobile.

## Conséquences

- Une faille XSS sur le front permettrait de voler le jeton de rafraîchissement. On limite le risque : pas de dangerouslySetInnerHTML, React échappe le contenu par défaut, durée de vie limitée et rotation.
- La déconnexion et la suppression de compte doivent révoquer les jetons en base.
