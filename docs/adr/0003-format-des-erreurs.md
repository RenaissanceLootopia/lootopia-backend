# ADR-003 : Format des erreurs de l'API

Statut : Accepté
Date : 24/11/2026

## Contexte

Le cahier des charges (DOC-02 §8) impose le format RFC 9457 et une liste de types d'erreur. Le front doit pouvoir afficher un message clair sans jamais montrer de détail technique.

## Décision

- Toutes les erreurs sont renvoyées en application/problem+json avec ProblemDetail de Spring, depuis un @RestControllerAdvice unique.
- Types utilisés : /errors/validation (400), /errors/unauthenticated (401), /errors/forbidden (403), /errors/not-found (404), /errors/conflict (409), /errors/too-many-attempts (429), /errors/internal (500).
- 400 : une propriété "errors" liste les champs fautifs, sous la forme {"field": "...", "message": "..."}.
- 409 de publication : une propriété "missing" liste ce qui manque à la chasse.
- 429 : une propriété "retryAfterSeconds".
- 401 et 403 de Spring Security passent par le même format (AuthenticationEntryPoint, AccessDeniedHandler).
- 500 : message générique uniquement, l'exception est loguée côté serveur.
- Une ressource d'un autre utilisateur renvoie 403, une chasse non publiée vue par un Joueur renvoie 404.

## Conséquences

- Le front a une seule fonction de traduction des erreurs.
- Les messages du "detail" sont en français et peuvent être affichés tels quels pour les 409.
