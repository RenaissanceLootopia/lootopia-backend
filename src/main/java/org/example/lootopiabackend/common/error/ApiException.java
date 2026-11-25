package org.example.lootopiabackend.common.error;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Erreur métier prévue, traduite en réponse RFC 9457 par {@link GlobalExceptionHandler}.
 * Le message est renvoyé tel quel au client dans "detail" : il doit être en français et sans détail technique.
 */
public class ApiException extends RuntimeException {

    private final ApiErrorType errorType;
    private final Map<String, Object> properties = new LinkedHashMap<>();

    public ApiException(ApiErrorType errorType, String detail) {
        super(detail);
        this.errorType = errorType;
    }

    /** Ajoute une propriété au corps de l'erreur, par exemple "retryAfterSeconds" pour un 429 (ADR-003). */
    public ApiException withProperty(String name, Object value) {
        properties.put(name, value);
        return this;
    }

    public ApiErrorType getErrorType() {
        return errorType;
    }

    public Map<String, Object> getProperties() {
        return Map.copyOf(properties);
    }
}
