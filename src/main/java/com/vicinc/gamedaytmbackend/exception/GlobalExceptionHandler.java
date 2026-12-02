package com.vicinc.gamedaytmbackend.exception;

import com.vicinc.gamedaytmbackend.security.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    public record ErrorResponse(
            Instant timestamp,
            int status,
            String error,
            String message,
            String path,
            Object details,
            Map<String, String> fieldErrors
    ) {
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> handleApiException(ApiException ex, HttpServletRequest request) {
        Object details = ex.getDetails() != null
                ? ex.getDetails()
                : Map.of("reason", ex.getStatus().name());
        logRequestFailure(ex.getStatus(), request, ex.getMessage(), null);
        return build(ex.getStatus(), ex.getMessage(), request, details, null);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest request) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (FieldError err : ex.getBindingResult().getFieldErrors()) {
            fieldErrors.putIfAbsent(err.getField(), err.getDefaultMessage());
        }
        String summary = fieldErrors.isEmpty()
                ? "Validatie mislukt"
                : "Validatie mislukt: " + String.join(", ", fieldErrors.values());
        Map<String, Object> details = Map.of(
                "reason", "VALIDATION_FAILED",
                "fields", fieldErrors
        );
        logRequestFailure(HttpStatus.BAD_REQUEST, request, summary, null);
        return build(HttpStatus.BAD_REQUEST, summary, request, details, fieldErrors);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintViolation(ConstraintViolationException ex, HttpServletRequest request) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        ex.getConstraintViolations().forEach(v ->
                fieldErrors.putIfAbsent(String.valueOf(v.getPropertyPath()), v.getMessage())
        );
        String msg = "Validatie mislukt" + (fieldErrors.isEmpty() ? "" : ": " + String.join(", ", fieldErrors.values()));
        Map<String, Object> details = Map.of(
                "reason", "CONSTRAINT_VIOLATION",
                "fields", fieldErrors
        );
        logRequestFailure(HttpStatus.BAD_REQUEST, request, msg, null);
        return build(HttpStatus.BAD_REQUEST, msg, request, details, fieldErrors.isEmpty() ? null : fieldErrors);
    }

    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class,
            MissingRequestHeaderException.class,
            ServletRequestBindingException.class,
            IllegalArgumentException.class
    })
    public ResponseEntity<ErrorResponse> handleBadPayload(Exception ex, HttpServletRequest request) {
        String message;
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("reason", "INVALID_REQUEST");

        if (ex instanceof MethodArgumentTypeMismatchException mismatch) {
            String required = mismatch.getRequiredType() != null ? mismatch.getRequiredType().getSimpleName() : "waarde";
            message = "Ongeldige parameter '" + mismatch.getName() + "' (verwacht type: " + required + ")";
            details.put("parameter", mismatch.getName());
            details.put("expectedType", required);
        } else if (ex instanceof MissingServletRequestParameterException missingParam) {
            message = "Verplichte queryparameter ontbreekt: " + missingParam.getParameterName();
            details.put("parameter", missingParam.getParameterName());
        } else if (ex instanceof MissingRequestHeaderException missingHeader) {
            message = "Verplichte header ontbreekt: " + missingHeader.getHeaderName();
            details.put("header", missingHeader.getHeaderName());
        } else if (ex instanceof HttpMessageNotReadableException) {
            message = "Ongeldige of onleesbare JSON-body";
            details.put("hint", "Controleer de JSON-opmaak en veldtypen in de request body");
        } else if (ex instanceof IllegalArgumentException && ex.getMessage() != null && !ex.getMessage().isBlank()) {
            message = sanitizeMessage(ex.getMessage());
        } else {
            message = "Ongeldige aanvraaggegevens of parameters";
        }

        logRequestFailure(HttpStatus.BAD_REQUEST, request, message, null);
        return build(HttpStatus.BAD_REQUEST, message, request, details, null);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleAuthentication(AuthenticationException ex, HttpServletRequest request) {
        String msg = "Authenticatie vereist of sessie verlopen";
        logRequestFailure(HttpStatus.UNAUTHORIZED, request, msg, null);
        return build(
                HttpStatus.UNAUTHORIZED,
                msg,
                request,
                Map.of("reason", "AUTHENTICATION_REQUIRED"),
                null
        );
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        String msg = "Toegang geweigerd: onvoldoende rechten voor deze actie";
        logRequestFailure(HttpStatus.FORBIDDEN, request, msg, null);
        return build(
                HttpStatus.FORBIDDEN,
                msg,
                request,
                Map.of("reason", "ACCESS_DENIED"),
                null
        );
    }

    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class, NoSuchElementException.class})
    public ResponseEntity<ErrorResponse> handleNotFound(Exception ex, HttpServletRequest request) {
        String msg = "Endpoint of item niet gevonden: " + request.getRequestURI();
        logRequestFailure(HttpStatus.NOT_FOUND, request, msg, null);
        return build(
                HttpStatus.NOT_FOUND,
                msg,
                request,
                Map.of("reason", "NOT_FOUND"),
                null
        );
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethodNotAllowed(
            HttpRequestMethodNotSupportedException ex,
            HttpServletRequest request
    ) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("reason", "METHOD_NOT_ALLOWED");
        details.put("method", ex.getMethod());
        if (ex.getSupportedHttpMethods() != null) {
            details.put("supportedMethods", ex.getSupportedHttpMethods().stream().map(Object::toString).toList());
        }
        logRequestFailure(HttpStatus.METHOD_NOT_ALLOWED, request, ex.getMessage(), null);
        return build(HttpStatus.METHOD_NOT_ALLOWED, ex.getMessage(), request, details, null);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleUnsupportedMediaType(
            HttpMediaTypeNotSupportedException ex,
            HttpServletRequest request
    ) {
        logRequestFailure(HttpStatus.UNSUPPORTED_MEDIA_TYPE, request, ex.getMessage(), null);
        return build(
                HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                ex.getMessage(),
                request,
                Map.of("reason", "UNSUPPORTED_MEDIA_TYPE"),
                null
        );
    }

    @ExceptionHandler({
            PessimisticLockingFailureException.class,
            OptimisticLockingFailureException.class
    })
    public ResponseEntity<ErrorResponse> handleLockConflict(Exception ex, HttpServletRequest request) {
        String msg = "Gelijktijdige wijziging op hetzelfde record; probeer het direct opnieuw";
        logRequestFailure(HttpStatus.CONFLICT, request, msg + " (" + ex.getClass().getSimpleName() + ")", ex);
        return build(
                HttpStatus.CONFLICT,
                msg,
                request,
                Map.of("reason", "CONCURRENT_MODIFICATION"),
                null
        );
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrity(DataIntegrityViolationException ex, HttpServletRequest request) {
        Throwable root = ex.getMostSpecificCause();
        String causeName = root != null ? root.getClass().getSimpleName() : ex.getClass().getSimpleName();
        String msg = "Databaseconflict: gegevens voldoen niet aan unieke of gekoppelde voorwaarden";
        logRequestFailure(HttpStatus.CONFLICT, request, msg + " [" + causeName + "]", ex);
        return build(
                HttpStatus.CONFLICT,
                msg,
                request,
                Map.of("reason", "DATA_INTEGRITY_CONFLICT", "cause", causeName),
                null
        );
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ErrorResponse> handleDataAccess(DataAccessException ex, HttpServletRequest request) {
        Throwable root = ex.getMostSpecificCause();
        String causeName = root != null ? root.getClass().getSimpleName() : ex.getClass().getSimpleName();
        logRequestFailure(HttpStatus.INTERNAL_SERVER_ERROR, request, "Databasefout [" + causeName + "]", ex);
        return build(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Er is een databasefout opgetreden tijdens het verwerken van de aanvraag",
                request,
                Map.of("reason", "DATABASE_ERROR", "cause", causeName),
                null
        );
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGeneric(Exception ex, HttpServletRequest request) {
        logRequestFailure(HttpStatus.INTERNAL_SERVER_ERROR, request, ex.getClass().getSimpleName(), ex);
        return build(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Onverwachte serverfout",
                request,
                Map.of("reason", "INTERNAL_ERROR", "errorType", ex.getClass().getSimpleName()),
                null
        );
    }

    private static ResponseEntity<ErrorResponse> build(
            HttpStatus status,
            String message,
            HttpServletRequest request,
            Object details,
            Map<String, String> fieldErrors
    ) {
        return ResponseEntity.status(status).body(new ErrorResponse(
                Instant.now(),
                status.value(),
                status.getReasonPhrase(),
                message,
                request.getRequestURI(),
                details,
                fieldErrors
        ));
    }

    private static void logRequestFailure(HttpStatus status, HttpServletRequest request, String message, Throwable ex) {
        String method = request != null ? request.getMethod() : "?";
        String path = request != null ? request.getRequestURI() : "?";
        ActorContext actor = currentActor();
        String safeMessage = sanitizeMessage(message);

        if (status.is5xxServerError()) {
            log.error("[API {}] {} {} (actor={}, role={}) -> {}",
                    status.value(), method, path, actor.username(), actor.role(), safeMessage, ex);
        } else {
            log.warn("[API {}] {} {} (actor={}, role={}) -> {}",
                    status.value(), method, path, actor.username(), actor.role(), safeMessage);
        }
    }

    public static ActorContext currentActor() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return new ActorContext("anonymous", "NONE");
        }
        if (auth.getPrincipal() instanceof AuthenticatedUser u) {
            return new ActorContext(
                    u.username() != null ? u.username() : "unknown",
                    u.role() != null ? u.role().name() : "UNKNOWN"
            );
        }
        String roles = auth.getAuthorities() != null ? auth.getAuthorities().toString() : "[]";
        return new ActorContext(String.valueOf(auth.getName()), roles);
    }

    public record ActorContext(String username, String role) {
    }

    private static String sanitizeMessage(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        return raw.replaceAll("(?i)(password|passwordHash|secret|token|authorization)=[^,\\s\\}]+", "$1=***");
    }
}
