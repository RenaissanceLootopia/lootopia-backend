package org.example.lootopiabackend.auth;

import java.time.Instant;

import org.example.lootopiabackend.common.error.ApiErrorType;
import org.example.lootopiabackend.common.error.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Rafraîchissement et fermeture de session à partir du jeton de rafraîchissement (RG-24, ADR-002). */
@Service
public class SessionService {

    static final String INVALID_SESSION = "Votre session a expiré. Veuillez vous reconnecter.";

    private final RefreshTokenRepository refreshTokenRepository;
    private final UserRepository userRepository;
    private final TokenService tokenService;

    public SessionService(RefreshTokenRepository refreshTokenRepository, UserRepository userRepository,
            TokenService tokenService) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.userRepository = userRepository;
        this.tokenService = tokenService;
    }

    /**
     * Échange un jeton de rafraîchissement valide contre une nouvelle paire de jetons. L'ancien est révoqué
     * tout de suite (rotation). Un jeton inconnu, expiré ou déjà révoqué donne un 401.
     */
    // La révocation de toutes les sessions doit être enregistrée même si on répond ensuite par un 401.
    @Transactional(noRollbackFor = ApiException.class)
    public LoginResponse refresh(String refreshToken) {
        Instant now = Instant.now();
        RefreshToken token = refreshTokenRepository.findByTokenHash(TokenService.sha256(refreshToken))
                .orElseThrow(SessionService::invalidSession);

        if (token.isRevoked()) {
            // RG-24 : un jeton déjà utilisé qui revient a probablement été volé, on coupe toutes les sessions du compte.
            refreshTokenRepository.revokeAllActive(token.getUserId(), now);
            throw invalidSession();
        }
        if (token.isExpired(now)) {
            throw invalidSession();
        }

        token.revoke(now);
        User user = userRepository.findById(token.getUserId()).orElseThrow(SessionService::invalidSession);
        return tokenService.openSession(user);
    }

    /** Révoque le jeton s'il existe. Ne dit jamais s'il était valide, révoqué ou inconnu. */
    @Transactional
    public void logout(String refreshToken) {
        refreshTokenRepository.findByTokenHash(TokenService.sha256(refreshToken))
                .ifPresent(token -> token.revoke(Instant.now()));
    }

    private static ApiException invalidSession() {
        return new ApiException(ApiErrorType.UNAUTHENTICATED, INVALID_SESSION);
    }
}
