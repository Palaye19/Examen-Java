package sn.isep.tprest.exception;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingPathVariableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import sn.isep.tprest.entity.User;

/**
 * Centralise les erreurs : un seul format JSON, des statuts conformes au sujet,
 * et jamais de détail SQL, de trace, de mot de passe, de hachage ni de token.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    static final String INVALID_DATA = "Données invalides";
    static final String UNREADABLE_BODY = "Corps JSON illisible ou non conforme";

    @ExceptionHandler(ValidationException.class)
    public ResponseEntity<ApiError> handleValidation(ValidationException ex, HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, INVALID_DATA, ex.getErrors(), request);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(ResourceNotFoundException ex, HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, ex.getMessage(), null, request);
    }

    @ExceptionHandler(EmailAlreadyUsedException.class)
    public ResponseEntity<ApiError> handleEmailConflict(EmailAlreadyUsedException ex, HttpServletRequest request) {
        return emailConflict(request);
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ApiError> handleBadCredentials(InvalidCredentialsException ex, HttpServletRequest request) {
        return build(HttpStatus.UNAUTHORIZED, InvalidCredentialsException.MESSAGE, null, request);
    }

    /** Identifiant non convertible, ex. /api/products/abc : 400. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleTypeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, "Paramètre invalide",
                Map.of(ex.getName(), "Valeur non convertible dans le type attendu (entier positif)"), request);
    }

    @ExceptionHandler(MissingPathVariableException.class)
    public ResponseEntity<ApiError> handleMissingPath(MissingPathVariableException ex, HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, "Paramètre manquant", Map.of(ex.getVariableName(), "Obligatoire"), request);
    }

    /** Corps JSON absent, mal formé, champ inconnu, type ou rôle invalide : 400. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadable(HttpMessageNotReadableException ex, HttpServletRequest request) {
        Throwable cause = ex.getCause();

        if (cause instanceof UnrecognizedPropertyException unknown) {
            String field = unknown.getPropertyName();
            String message = "role".equals(field) && request.getRequestURI().endsWith("/auth/register")
                    ? "Le rôle ne peut pas être choisi à l'inscription : le serveur attribue USER"
                    : "Champ non autorisé pour cette opération";
            return build(HttpStatus.BAD_REQUEST, INVALID_DATA, Map.of(field, message), request);
        }
        if (cause instanceof InvalidFormatException format) {
            String field = fieldPath(format);
            Class<?> target = format.getTargetType();
            String message;
            if (target != null && target.isEnum()) {
                String allowed = Arrays.stream(target.getEnumConstants()).map(Object::toString)
                        .collect(Collectors.joining(", "));
                message = "Valeur inconnue. Valeurs acceptées : " + allowed;
            } else {
                message = "Format de valeur invalide";
            }
            return build(HttpStatus.BAD_REQUEST, INVALID_DATA, Map.of(field, message), request);
        }
        if (cause instanceof MismatchedInputException mismatch && !mismatch.getPath().isEmpty()) {
            return build(HttpStatus.BAD_REQUEST, INVALID_DATA,
                    Map.of(fieldPath(mismatch), "Type de valeur incorrect"), request);
        }
        return build(HttpStatus.BAD_REQUEST, UNREADABLE_BODY, null, request);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiError> handleMethod(HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
        return build(HttpStatus.METHOD_NOT_ALLOWED, "Méthode HTTP non prise en charge pour cette URI", null, request);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiError> handleMediaType(HttpMediaTypeNotSupportedException ex, HttpServletRequest request) {
        return build(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Content-Type attendu : application/json", null, request);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiError> handleNoResource(NoResourceFoundException ex, HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, "Ressource introuvable", null, request);
    }

    /**
     * Filet de sécurité pour les écritures concurrentes : seule la contrainte uk_users_email
     * devient un 409. Toute autre erreur d'intégrité reste une erreur interne, sans détail SQL.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> handleIntegrity(DataIntegrityViolationException ex, HttpServletRequest request) {
        if (DatabaseErrors.isUniqueViolation(ex, User.EMAIL_UNIQUE_CONSTRAINT)) {
            return emailConflict(request);
        }
        log.error("Violation d'intégrité non prévue sur {} ({})", request.getRequestURI(), ex.getClass().getSimpleName());
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "Erreur interne du serveur", null, request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception ex, HttpServletRequest request) {
        // Exceptions Spring MVC portant déjà un statut 4xx (406, en-tête manquant...) : on garde ce statut.
        if (ex instanceof org.springframework.web.ErrorResponse errorResponse
                && errorResponse.getStatusCode().is4xxClientError()) {
            HttpStatus status = HttpStatus.valueOf(errorResponse.getStatusCode().value());
            return build(status, "Requête invalide", null, request);
        }
        log.error("Erreur non gérée sur {} : {}", request.getRequestURI(), ex.getClass().getName());
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "Erreur interne du serveur", null, request);
    }

    // ------------------------------------------------------------------

    private ResponseEntity<ApiError> emailConflict(HttpServletRequest request) {
        return build(HttpStatus.CONFLICT, "Cet email est déjà utilisé par un autre compte",
                Map.of("email", "Email déjà attribué à un autre compte"), request);
    }

    private static String fieldPath(JsonMappingException ex) {
        String path = ex.getPath().stream()
                .map(ref -> ref.getFieldName() != null ? ref.getFieldName() : "[" + ref.getIndex() + "]")
                .collect(Collectors.joining("."));
        return path.isEmpty() ? "body" : path;
    }

    private static ResponseEntity<ApiError> build(HttpStatus status, String message,
                                                  Map<String, String> errors, HttpServletRequest request) {
        Map<String, String> safeErrors = errors == null ? null : new LinkedHashMap<>(errors);
        return ResponseEntity.status(status)
                .body(ApiError.of(status.value(), message, safeErrors, request.getRequestURI()));
    }
}
