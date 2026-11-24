package org.example.lootopiabackend.auth;

import java.time.Instant;
import java.util.Locale;

import org.example.lootopiabackend.common.error.ApiErrorType;
import org.example.lootopiabackend.common.error.ApiException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    static final String EMAIL_TAKEN = "Cet e-mail est déjà utilisé.";
    static final String PSEUDO_TAKEN = "Ce pseudo est déjà utilisé.";
    static final String BOTH_TAKEN = "Cet e-mail et ce pseudo sont déjà utilisés.";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Crée un compte à partir d'une requête déjà validée. Refuse avec un 409 si l'e-mail ou le pseudo est pris,
     * en précisant lequel.
     */
    @Transactional
    public UserResponse register(RegisterRequest request) {
        // RG-01 : alice@exemple.fr et Alice@Exemple.fr sont le même compte.
        String email = request.email().toLowerCase(Locale.ROOT);
        String pseudo = request.pseudo();

        boolean emailTaken = userRepository.existsByEmail(email);
        boolean pseudoTaken = userRepository.existsByPseudoIgnoreCase(pseudo);
        if (emailTaken || pseudoTaken) {
            throw conflict(emailTaken, pseudoTaken);
        }

        User user = new User(email, pseudo, passwordEncoder.encode(request.password()),
                Role.valueOf(request.role()), Instant.now());
        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            // Deux inscriptions simultanées peuvent passer la vérification ci-dessus : l'index unique tranche.
            String cause = String.valueOf(ex.getMostSpecificCause().getMessage());
            throw conflict(cause.contains("ux_users_email"), cause.contains("ux_users_pseudo"));
        }
        return UserResponse.from(user);
    }

    private static ApiException conflict(boolean emailTaken, boolean pseudoTaken) {
        String detail = emailTaken && pseudoTaken ? BOTH_TAKEN : emailTaken ? EMAIL_TAKEN : PSEUDO_TAKEN;
        return new ApiException(ApiErrorType.CONFLICT, detail);
    }
}
