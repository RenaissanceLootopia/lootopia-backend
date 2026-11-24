package org.example.lootopiabackend.auth;

import java.util.UUID;

/** Compte tel que renvoyé au client. RG-02 : ni le mot de passe ni son hash. */
public record UserResponse(UUID id, String email, String pseudo, Role role) {

    static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getPseudo(), user.getRole());
    }
}
