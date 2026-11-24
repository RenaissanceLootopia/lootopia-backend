package org.example.lootopiabackend.common.error;

/** Un champ refusé dans une erreur 400, avec la règle qu'il ne respecte pas. */
public record FieldError(String field, String message) {
}
