package org.example.lootopiabackend.common.error;

/**
 * Erreur métier prévue, traduite en réponse RFC 9457 par {@link GlobalExceptionHandler}.
 * Le message est renvoyé tel quel au client dans "detail" : il doit être en français et sans détail technique.
 */
public class ApiException extends RuntimeException {

    private final ApiErrorType errorType;

    public ApiException(ApiErrorType errorType, String detail) {
        super(detail);
        this.errorType = errorType;
    }

    public ApiErrorType getErrorType() {
        return errorType;
    }
}
