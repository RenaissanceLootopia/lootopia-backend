package org.example.lootopiabackend.common.error;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Routes qui n'existent que dans les tests, pour provoquer chaque type d'erreur. */
@RestController
class ErrorTestController {

    record PseudoRequest(@Size(min = 3, max = 20, message = "3 à 20 caractères") String pseudo) {
    }

    @GetMapping("/api/test-errors/unexpected")
    String unexpected() {
        throw new IllegalStateException("Détail technique qui ne doit pas sortir");
    }

    @GetMapping("/api/test-errors/conflict")
    String conflict() {
        throw new ApiException(ApiErrorType.CONFLICT, "Ce pseudo est déjà utilisé.");
    }

    @PostMapping("/api/test-errors/validation")
    String validation(@Valid @RequestBody PseudoRequest request) {
        return request.pseudo();
    }

    @GetMapping("/api/test-errors/not-owner")
    String notOwner() {
        throw new ApiException(ApiErrorType.FORBIDDEN, "Cette chasse ne vous appartient pas.");
    }

    @GetMapping("/api/test-errors/organizer-only")
    @PreAuthorize("hasRole('ORGANISATEUR')")
    String organizerOnly() {
        return "ok";
    }
}
