package org.example.lootopiabackend.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Session", description = "Inscription, connexion, rafraîchissement et déconnexion, sans jeton d'accès.")
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final LoginService loginService;
    private final SessionService sessionService;

    public AuthController(AuthService authService, LoginService loginService, SessionService sessionService) {
        this.authService = authService;
        this.loginService = loginService;
        this.sessionService = sessionService;
    }

    @Operation(summary = "Créer un compte Joueur ou Organisateur")
    @ApiResponse(responseCode = "409", description = "E-mail ou pseudo déjà utilisé")
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @Operation(summary = "Se connecter et recevoir une paire de jetons")
    // Déclarer une erreur fait disparaître la réponse de succès par défaut, on la redonne.
    @ApiResponse(responseCode = "200", description = "Connexion réussie")
    @ApiResponse(responseCode = "401", description = "Identifiants incorrects")
    @ApiResponse(responseCode = "429", description = "Compte bloqué après 5 échecs, voir retryAfterSeconds")
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return loginService.login(request);
    }

    @Operation(summary = "Échanger le jeton de rafraîchissement contre une nouvelle paire")
    @ApiResponse(responseCode = "200", description = "Nouvelle paire de jetons")
    @ApiResponse(responseCode = "401", description = "Jeton inconnu, expiré ou déjà utilisé")
    @PostMapping("/refresh")
    public LoginResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return sessionService.refresh(request.refreshToken());
    }

    @Operation(summary = "Révoquer le jeton de rafraîchissement")
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody RefreshRequest request) {
        sessionService.logout(request.refreshToken());
    }
}
