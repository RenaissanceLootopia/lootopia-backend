package org.example.lootopiabackend.common.security;

import java.util.UUID;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** Accès à l'utilisateur connecté depuis n'importe quel composant. */
public final class CurrentUser {

    private CurrentUser() {
    }

    /**
     * Id de l'utilisateur connecté, ou null si personne ne l'est.
     * Le nom du principal est l'id du compte (le "sub" du jeton d'accès, ADR-002).
     */
    public static UUID idOrNull() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication instanceof AnonymousAuthenticationToken) {
            return null;
        }
        try {
            return UUID.fromString(authentication.getName());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
