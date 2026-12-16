package org.example.lootopiabackend.hunt;

import java.util.UUID;

/** Nombre d'étapes d'une chasse, calculé par la base sans charger les étapes. */
record StepCount(UUID huntId, long count) {
}
