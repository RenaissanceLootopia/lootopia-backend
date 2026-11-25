package org.example.lootopiabackend.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import org.example.lootopiabackend.audit.AuditEventType;
import org.example.lootopiabackend.audit.AuditService;
import org.example.lootopiabackend.common.error.ApiErrorType;
import org.example.lootopiabackend.common.error.ApiException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class LoginService {

    static final String BAD_CREDENTIALS = "E-mail ou mot de passe incorrect.";
    static final String LOCKED = "Trop de tentatives de connexion. Réessayez plus tard.";

    // RG-23 : 5 échecs en 15 minutes bloquent le compte pendant 15 minutes.
    static final int MAX_FAILURES = 5;
    static final Duration FAILURE_WINDOW = Duration.ofMinutes(15);
    static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;
    private final TokenService tokenService;
    // Hash d'un mot de passe que personne ne connaît, comparé quand l'e-mail est inconnu.
    private final String dummyHash;

    public LoginService(UserRepository userRepository, PasswordEncoder passwordEncoder, AuditService auditService,
            TokenService tokenService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
        this.tokenService = tokenService;
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    /**
     * Vérifie les identifiants et ouvre une session. Un e-mail inconnu et un mauvais mot de passe donnent
     * la même erreur 401, un compte bloqué donne un 429 même avec le bon mot de passe (RG-23).
     */
    public LoginResponse login(LoginRequest request) {
        Optional<User> found = userRepository.findByEmail(request.email().toLowerCase(Locale.ROOT));
        if (found.isEmpty()) {
            // Même calcul BCrypt que pour un compte existant, pour ne pas révéler par le temps de réponse
            // qu'un e-mail n'est pas inscrit. RG-17 : l'e-mail saisi n'est pas journalisé.
            passwordEncoder.matches(request.password(), dummyHash);
            auditService.record(AuditEventType.LOGIN_FAILURE, null, null);
            throw new ApiException(ApiErrorType.UNAUTHENTICATED, BAD_CREDENTIALS);
        }

        User user = found.get();
        Instant now = Instant.now();
        Optional<Instant> lockedAt = auditService.lastSince(AuditEventType.LOGIN_LOCKED, user.getId(),
                now.minus(LOCK_DURATION));
        if (lockedAt.isPresent()) {
            // Les tentatives pendant le blocage ne sont pas comptées, sinon le blocage se prolongerait.
            throw locked(lockedAt.get().plus(LOCK_DURATION), now);
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            auditService.record(AuditEventType.LOGIN_FAILURE, user.getId(), null);
            long failures = auditService.countSince(AuditEventType.LOGIN_FAILURE, user.getId(),
                    now.minus(FAILURE_WINDOW));
            if (failures >= MAX_FAILURES) {
                auditService.record(AuditEventType.LOGIN_LOCKED, user.getId(), null);
            }
            throw new ApiException(ApiErrorType.UNAUTHENTICATED, BAD_CREDENTIALS);
        }

        auditService.record(AuditEventType.LOGIN_SUCCESS, user.getId(), null);
        return tokenService.openSession(user);
    }

    private static ApiException locked(Instant until, Instant now) {
        long retryAfter = Math.max(1, Duration.between(now, until).toSeconds());
        return new ApiException(ApiErrorType.TOO_MANY_ATTEMPTS, LOCKED).withProperty("retryAfterSeconds", retryAfter);
    }
}
