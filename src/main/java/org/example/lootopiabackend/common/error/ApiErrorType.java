package org.example.lootopiabackend.common.error;

import java.net.URI;

import org.springframework.http.HttpStatus;

/**
 * Types d'erreur de l'API (DOC-02 §8, ADR-003), avec le titre et le message par défaut renvoyés au client.
 */
public enum ApiErrorType {

    VALIDATION(HttpStatus.BAD_REQUEST, "/errors/validation", "Requête invalide",
            "Certains champs ne respectent pas les règles attendues."),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "/errors/unauthenticated", "Non authentifié",
            "Vous devez être connecté pour accéder à cette ressource."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "/errors/forbidden", "Accès refusé",
            "Vous n'avez pas accès à cette page."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "/errors/not-found", "Ressource introuvable",
            "La ressource demandée n'existe pas."),
    CONFLICT(HttpStatus.CONFLICT, "/errors/conflict", "Conflit",
            "La requête est en conflit avec l'état actuel de la ressource."),
    TOO_MANY_ATTEMPTS(HttpStatus.TOO_MANY_REQUESTS, "/errors/too-many-attempts", "Trop de tentatives",
            "Trop de tentatives, réessayez plus tard."),
    INTERNAL(HttpStatus.INTERNAL_SERVER_ERROR, "/errors/internal", "Erreur interne",
            "Une erreur est survenue, réessayez plus tard.");

    private final HttpStatus status;
    private final URI type;
    private final String title;
    private final String defaultDetail;

    ApiErrorType(HttpStatus status, String type, String title, String defaultDetail) {
        this.status = status;
        this.type = URI.create(type);
        this.title = title;
        this.defaultDetail = defaultDetail;
    }

    public HttpStatus status() {
        return status;
    }

    public URI type() {
        return type;
    }

    public String title() {
        return title;
    }

    public String defaultDetail() {
        return defaultDetail;
    }

    /** Retrouve le type correspondant à un code HTTP, ou null si aucun type n'est défini pour ce code. */
    public static ApiErrorType fromStatus(int status) {
        for (ApiErrorType errorType : values()) {
            if (errorType.status.value() == status) {
                return errorType;
            }
        }
        return null;
    }
}
