package org.example.lootopiabackend.hunt;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;

/** Corps de PUT .../steps/order : tous les identifiants d'étapes de la chasse, dans le nouvel ordre (RG-09). */
public record StepOrderRequest(

        @NotNull(message = "La liste des étapes est obligatoire.")
        List<UUID> stepIds) {
}
