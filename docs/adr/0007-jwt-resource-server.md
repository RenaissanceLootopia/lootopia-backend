# ADR-007 : Jetons d'accès avec le Resource Server de Spring Security

Statut : Accepté
Date : 25/11/2026

## Contexte

L'ADR-002 fixe le principe des jetons : un JWT HS256 de 15 minutes, qui contient l'id du compte (sub) et son rôle. Il reste à choisir comment le signer, comment le vérifier sur chaque requête et comment remplir le contexte de sécurité. C'est du code sensible : une erreur dans la vérification de signature ou d'expiration ouvre l'API à tout le monde.

## Décision

- Dépendance `spring-boot-starter-security-oauth2-resource-server` (Spring Security, avec la bibliothèque Nimbus JOSE).
- Signature : `NimbusJwtEncoder` avec la clé de la variable `JWT_SECRET`. L'API refuse de démarrer si la clé fait moins de 32 octets.
- Vérification : le filtre Bearer de Spring Security, avec un `NimbusJwtDecoder` limité à HS256. Il contrôle la signature et l'expiration (60 secondes de tolérance d'horloge).
- Le `sub` devient le nom du principal (lu par `CurrentUser.idOrNull()`), la claim `role` devient `ROLE_JOUEUR` ou `ROLE_ORGANISATEUR`.
- Les 401 et 403 du filtre passent par `ProblemDetailSecurityHandler`, donc au format de l'ADR-003.
- L'en-tête Authorization est ignoré sur `/api/auth/login`, `/api/auth/register`, `/api/auth/refresh` et `/api/auth/logout`, pour qu'un jeton expiré envoyé par le front ne fasse pas échouer la connexion, le rafraîchissement ou la déconnexion.

## Alternatives écartées

- jjwt et un filtre écrit par l'équipe : plus explicite à lire, mais c'est à nous de gérer la lecture de l'en-tête, les cas d'erreur et les pièges connus (algorithme "none", confusion d'algorithmes). Le Resource Server le fait déjà et il est maintenu par l'équipe Spring Security.
- Clés asymétriques (RS256) : utiles quand d'autres services doivent vérifier les jetons sans pouvoir en émettre. Ce n'est pas le cas ici, une seule API émet et vérifie.

## Conséquences

- Le nom "OAuth2" de la dépendance peut surprendre : on n'utilise ni serveur d'autorisation ni flux OAuth2, seulement la partie qui vérifie des JWT.
- Le secret doit être différent sur chaque environnement et ne jamais être commité. Les tests utilisent une clé dédiée dans `src/test/resources/config/application.properties`.
- Changer de clé invalide tous les jetons d'accès en cours, les utilisateurs devront rafraîchir leur session.
