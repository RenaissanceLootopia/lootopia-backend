package org.example.lootopiabackend.auth;

import jakarta.validation.constraints.NotBlank;

/**
 * Corps de POST /api/auth/login. Pas de contrôle de format ici : un identifiant mal formé est simplement
 * un mauvais identifiant, avec la même réponse 401.
 */
public record LoginRequest(
        @NotBlank(message = "L'e-mail est obligatoire.") String email,
        @NotBlank(message = "Le mot de passe est obligatoire.") String password) {

    /** Masque le mot de passe si la requête finit dans un log. */
    @Override
    public String toString() {
        return "LoginRequest[***]";
    }
}
