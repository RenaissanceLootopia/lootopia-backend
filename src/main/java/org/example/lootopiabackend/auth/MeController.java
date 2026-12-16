package org.example.lootopiabackend.auth;

import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.example.lootopiabackend.common.error.ApiErrorType;
import org.example.lootopiabackend.common.error.ApiException;
import org.example.lootopiabackend.common.security.CurrentUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Utilisateur connecté, pour que le front restaure la session après un rechargement (EF-003). */
@Tag(name = "Compte")
@RestController
public class MeController {

    private final UserRepository userRepository;

    public MeController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Operation(summary = "Lire le compte connecté")
    @GetMapping("/api/me")
    public UserResponse me() {
        UUID userId = CurrentUser.idOrNull();
        if (userId == null) {
            throw unauthenticated();
        }
        // Un jeton encore valide peut survivre quelques minutes à la suppression de son compte.
        return userRepository.findById(userId).map(UserResponse::from).orElseThrow(MeController::unauthenticated);
    }

    private static ApiException unauthenticated() {
        return new ApiException(ApiErrorType.UNAUTHENTICATED, ApiErrorType.UNAUTHENTICATED.defaultDetail());
    }
}
