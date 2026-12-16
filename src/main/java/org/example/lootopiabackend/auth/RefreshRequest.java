package org.example.lootopiabackend.auth;

import jakarta.validation.constraints.NotBlank;

/** Corps de POST /api/auth/refresh et POST /api/auth/logout. */
public record RefreshRequest(@NotBlank(message = "Le jeton de rafraîchissement est obligatoire.") String refreshToken) {

    /** Masque le jeton si la requête finit dans un log (RG-17). */
    @Override
    public String toString() {
        return "RefreshRequest[***]";
    }
}
