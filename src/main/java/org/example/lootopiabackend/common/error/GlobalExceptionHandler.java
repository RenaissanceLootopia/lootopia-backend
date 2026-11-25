package org.example.lootopiabackend.common.error;

import java.util.List;

import jakarta.servlet.http.HttpServletRequest;

import org.example.lootopiabackend.audit.AuditEventType;
import org.example.lootopiabackend.audit.AuditService;
import org.example.lootopiabackend.common.security.CurrentUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Point unique de traduction des erreurs en application/problem+json (RFC 9457, ADR-003).
 * Les exceptions standard de Spring MVC (404, 405, corps illisible...) passent par la classe parente,
 * on remplace seulement leur type, leur titre et leur message.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final AuditService auditService;

    public GlobalExceptionHandler(AuditService auditService) {
        this.auditService = auditService;
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ProblemDetail> handleApiException(ApiException ex, HttpServletRequest request) {
        if (ex.getErrorType() == ApiErrorType.FORBIDDEN) {
            // 403 de propriété levés par les services (ressource d'un autre utilisateur).
            recordAccessDenied(request);
        }
        ResponseEntity<ProblemDetail> response = problem(ex.getErrorType(), ex.getMessage());
        ex.getProperties().forEach(response.getBody()::setProperty);
        return response;
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ProblemDetail> handleAuthentication(AuthenticationException ex) {
        return problem(ApiErrorType.UNAUTHENTICATED, ApiErrorType.UNAUTHENTICATED.defaultDetail());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        // Couvre @PreAuthorize et, via ProblemDetailSecurityHandler, les refus des filtres de Spring Security.
        recordAccessDenied(request);
        return problem(ApiErrorType.FORBIDDEN, ApiErrorType.FORBIDDEN.defaultDetail());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpected(Exception ex) {
        // Le client ne reçoit que le message générique, le détail reste dans les logs du serveur.
        log.error("Erreur inattendue", ex);
        return problem(ApiErrorType.INTERNAL, ApiErrorType.INTERNAL.defaultDetail());
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldError> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> new FieldError(error.getField(), error.getDefaultMessage()))
                .toList();
        ProblemDetail body = ProblemDetail.forStatus(status);
        body.setProperty("errors", errors);
        return handleExceptionInternal(ex, body, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
            HttpStatusCode statusCode, WebRequest request) {
        ApiErrorType errorType = ApiErrorType.fromStatus(statusCode.value());
        if (errorType == null && statusCode.is5xxServerError()) {
            errorType = ApiErrorType.INTERNAL;
        }
        if (errorType == ApiErrorType.INTERNAL) {
            log.error("Erreur inattendue", ex);
        }
        // Pour les exceptions standard, Spring passe un corps null et le construit ensuite depuis l'exception.
        if (body == null && ex instanceof ErrorResponse errorResponse) {
            body = errorResponse.getBody();
        }
        if (body instanceof ProblemDetail problem && errorType != null) {
            applyType(problem, errorType, errorType.defaultDetail());
        }
        return super.handleExceptionInternal(ex, body, headers, statusCode, request);
    }

    /** RG-17 : seuls la méthode et le chemin sont notés, jamais les paramètres ni le corps de la requête. */
    private void recordAccessDenied(HttpServletRequest request) {
        auditService.record(AuditEventType.ACCESS_DENIED, CurrentUser.idOrNull(),
                request.getMethod() + " " + request.getRequestURI());
    }

    private static ResponseEntity<ProblemDetail> problem(ApiErrorType errorType, String detail) {
        ProblemDetail body = ProblemDetail.forStatus(errorType.status());
        applyType(body, errorType, detail);
        return ResponseEntity.status(errorType.status()).body(body);
    }

    private static void applyType(ProblemDetail problem, ApiErrorType errorType, String detail) {
        problem.setStatus(errorType.status().value());
        problem.setType(errorType.type());
        problem.setTitle(errorType.title());
        problem.setDetail(detail);
    }
}
