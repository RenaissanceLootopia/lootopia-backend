package org.example.lootopiabackend.auth;

import java.util.UUID;

/** Réponse de connexion : les deux jetons dans le corps, pour le web comme pour le mobile (ADR-002). */
public record LoginResponse(String accessToken, String refreshToken, long expiresIn, LoggedUser user) {

    public record LoggedUser(UUID id, String pseudo, Role role) {
    }
}
