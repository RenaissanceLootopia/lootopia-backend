package org.example.lootopiabackend.audit;

/** Événements sensibles journalisés (RG-17). Toute nouvelle valeur doit aussi être ajoutée au CHECK de la table. */
public enum AuditEventType {
    LOGIN_SUCCESS,
    LOGIN_FAILURE,
    LOGIN_LOCKED,
    ACCESS_DENIED,
    HUNT_CREATED,
    HUNT_PUBLISHED,
    HUNT_CLOSED,
    HUNT_COMPLETED,
    ACCOUNT_DELETED
}
