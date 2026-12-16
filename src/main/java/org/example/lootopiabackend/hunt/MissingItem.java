package org.example.lootopiabackend.hunt;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Un point qui empêche de publier la chasse (RG-05). La position n'est renseignée que pour un manque d'étape,
 * et n'apparaît pas dans le JSON sinon.
 */
public record MissingItem(
        String code,
        String message,
        @JsonInclude(JsonInclude.Include.NON_NULL) Integer position) {

    static MissingItem of(String code, String message) {
        return new MissingItem(code, message, null);
    }
}
