package org.example.lootopiabackend.auth;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Corps de POST /api/auth/register.
 * Le rôle est reçu en texte et non en enum : une valeur inconnue donne ainsi une erreur 400 sur le champ "role",
 * au lieu d'un corps illisible sans indication du champ fautif.
 */
public record RegisterRequest(

        // RG-01. @Email seul accepte "alice@exemple" : on exige en plus un point dans le domaine.
        @NotBlank(message = "L'e-mail est obligatoire.")
        @Size(max = 254, message = "L'e-mail ne doit pas dépasser 254 caractères.")
        @Email(regexp = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$", message = "L'e-mail n'est pas valide.")
        String email,

        // RG-01
        @NotBlank(message = "Le pseudo est obligatoire.")
        @Size(min = 3, max = 20, message = "Le pseudo doit contenir entre 3 et 20 caractères.")
        @Pattern(regexp = "^[A-Za-z0-9_-]*$",
                message = "Le pseudo ne peut contenir que des lettres, des chiffres, _ et -.")
        String pseudo,

        // RG-02
        @NotNull(message = "Le mot de passe est obligatoire.")
        @Size(min = 12, max = 64, message = "Le mot de passe doit contenir entre 12 et 64 caractères.")
        String password,

        // RG-03
        @NotNull(message = "Le rôle est obligatoire.")
        @Pattern(regexp = "JOUEUR|ORGANISATEUR", message = "Le rôle doit être JOUEUR ou ORGANISATEUR.")
        String role,

        // RG-22. @AssertTrue laisse passer null, d'où le @NotNull avec le même message.
        @NotNull(message = "Vous devez accepter les conditions d'utilisation.")
        @AssertTrue(message = "Vous devez accepter les conditions d'utilisation.")
        Boolean acceptTerms,

        // RG-27
        @NotNull(message = "Vous devez confirmer avoir 15 ans ou plus.")
        @AssertTrue(message = "Vous devez confirmer avoir 15 ans ou plus.")
        Boolean ageConfirmed) {

    /** Masque le mot de passe si la requête finit dans un log. */
    @Override
    public String toString() {
        return "RegisterRequest[email=" + email + ", pseudo=" + pseudo + ", role=" + role
                + ", acceptTerms=" + acceptTerms + ", ageConfirmed=" + ageConfirmed + "]";
    }
}
