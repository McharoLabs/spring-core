package tz.co.vodacom.mpesa.b2c.lib.core.web;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.NullMarked;
import tz.co.vodacom.mpesa.b2c.lib.core.exception.ApiException;
import tz.co.vodacom.mpesa.b2c.lib.core.response.AppResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.nio.file.NoSuchFileException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeoutException;
import org.jspecify.annotations.Nullable;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns exceptions into {@link AppResponse} errors. Register it by extending it:
 *
 * <pre>{@code
 * @RestControllerAdvice
 * public class ServiceSpecificExceptionHandler extends GlobalExceptionHandler {
 *     // add more @ExceptionHandler methods if needed
 * }
 * }</pre>
 *
 * <p>It covers {@link ApiException} and its subclasses, validation, unreadable numbers and dates, missing
 * files, every Spring MVC error (bad JSON, missing parameters, 404, 405, upload too big...), database
 * (including Spring Data JDBC's wrapped key violations), outgoing HTTP calls ({@code RestClient},
 * {@code RestTemplate}, {@code HttpClient}), timeouts, Spring Security and anything else (500). Messages of
 * unexpected and database errors are logged, never sent to the client.
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
@Slf4j
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    static final String CONFLICTING_DATA = "The request conflicts with existing data";
    static final String DATABASE_ERROR = "A database error occurred";
    static final String UNEXPECTED_ERROR = "An unexpected error occurred";

    // ---------------------------------------------------------------- application exceptions

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<AppResponse<Void>> handleApiException(ApiException ex, HttpServletRequest request) {
        logFailure(ex.getStatus(), ex);
        return respond(ex.getStatus(), ex.getMessage(), ex.getErrors(), request);
    }

    // ---------------------------------------------------------------- validation

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex,
            @NonNull HttpHeaders headers,
            @NonNull HttpStatusCode status,
            @NonNull WebRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            errors.putIfAbsent(error.getField(), error.getDefaultMessage());
        }
        for (ObjectError error : ex.getBindingResult().getGlobalErrors()) {
            errors.putIfAbsent(error.getObjectName(), error.getDefaultMessage());
        }
        return validationFailed(ex, errors, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex,
            @NonNull HttpHeaders headers,
            @NonNull HttpStatusCode status,
            @NonNull WebRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getParameterValidationResults().forEach(result -> result.getResolvableErrors().forEach(error ->
                errors.putIfAbsent(result.getMethodParameter().getParameterName(), error.getDefaultMessage())));
        return validationFailed(ex, errors, headers, status, request);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<AppResponse<Void>> handleConstraintViolation(ConstraintViolationException ex,
            HttpServletRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (ConstraintViolation<?> violation : ex.getConstraintViolations()) {
            errors.putIfAbsent(violation.getPropertyPath().toString(), violation.getMessage());
        }
        return respond(HttpStatus.BAD_REQUEST, "Validation failed", errors, request);
    }

    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<AppResponse<Void>> handleMultipart(MultipartException ex, HttpServletRequest request) {
        return respond(HttpStatus.BAD_REQUEST,
                "Invalid file upload. Send files as multipart/form-data and make sure they are not empty.",
                Map.of(), request);
    }

    /** A date or time in a parameter or a file that cannot be read. */
    @ExceptionHandler(DateTimeParseException.class)
    public ResponseEntity<AppResponse<Void>> handleDateTimeParse(DateTimeParseException ex, HttpServletRequest request) {
        log.debug("Invalid date or time: {}", ex.getMessage());
        return respond(HttpStatus.BAD_REQUEST, "Invalid date or time: " + ex.getParsedString(), Map.of(), request);
    }

    /** A number in a parameter or a file that cannot be read. */
    @ExceptionHandler(NumberFormatException.class)
    public ResponseEntity<AppResponse<Void>> handleNumberFormat(NumberFormatException ex, HttpServletRequest request) {
        log.debug("Invalid number: {}", ex.getMessage());
        return respond(HttpStatus.BAD_REQUEST, "Invalid number", Map.of(), request);
    }

    /** A file the request asked for (a report, an export) that is not on disk. */
    @ExceptionHandler({FileNotFoundException.class, NoSuchFileException.class})
    public ResponseEntity<AppResponse<Void>> handleFileNotFound(IOException ex, HttpServletRequest request) {
        log.warn("File not found: {}", ex.getMessage());
        return respond(HttpStatus.NOT_FOUND, "File not found", Map.of(), request);
    }

    // ---------------------------------------------------------------- database

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<AppResponse<Void>> handleDataIntegrityViolation(DataIntegrityViolationException ex,
            HttpServletRequest request) {
        log.warn("Data integrity violation: {}", ex.getMostSpecificCause().getMessage());
        return respond(HttpStatus.CONFLICT, CONFLICTING_DATA, Map.of(), request);
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<AppResponse<Void>> handleOptimisticLocking(OptimisticLockingFailureException ex,
            HttpServletRequest request) {
        return respond(HttpStatus.CONFLICT, "The resource was changed by someone else. Reload it and try again.",
                Map.of(), request);
    }

    @ExceptionHandler({DataAccessResourceFailureException.class, TransientDataAccessException.class})
    public ResponseEntity<AppResponse<Void>> handleDatabaseUnavailable(DataAccessException ex,
            HttpServletRequest request) {
        log.error("Database unavailable", ex);
        return respond(HttpStatus.SERVICE_UNAVAILABLE, "The database is temporarily unavailable", Map.of(), request);
    }

    /** Thrown by plain JDBC code when a unique key or foreign key is broken. */
    @ExceptionHandler(SQLIntegrityConstraintViolationException.class)
    public ResponseEntity<AppResponse<Void>> handleSqlIntegrityViolation(SQLIntegrityConstraintViolationException ex,
            HttpServletRequest request) {
        log.warn("Integrity constraint violation: {}", ex.getMessage());
        return respond(HttpStatus.CONFLICT, CONFLICTING_DATA, Map.of(), request);
    }

    /**
     * Any other database error. One that wraps a broken unique or foreign key (Spring Data JDBC's
     * {@code DbActionExecutionException} does) is a {@code 409}, like the direct ones.
     */
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<AppResponse<Void>> handleDataAccess(DataAccessException ex, HttpServletRequest request) {
        if (hasCause(ex, DataIntegrityViolationException.class) || hasCause(ex, SQLIntegrityConstraintViolationException.class)) {
            log.warn("Data integrity violation: {}", ex.getMostSpecificCause().getMessage());
            return respond(HttpStatus.CONFLICT, CONFLICTING_DATA, Map.of(), request);
        }
        log.error("Database error", ex);
        return respond(HttpStatus.INTERNAL_SERVER_ERROR, DATABASE_ERROR, Map.of(), request);
    }

    // ---------------------------------------------------------------- calls to other services

    @ExceptionHandler(RestClientResponseException.class)
    public ResponseEntity<AppResponse<Void>> handleUpstreamError(RestClientResponseException ex,
            HttpServletRequest request) {
        int upstreamStatus = ex.getStatusCode().value();
        log.warn("Upstream service responded with {}: {}", upstreamStatus, ex.getMessage());
        return respond(HttpStatus.BAD_GATEWAY, "Upstream service responded with an error",
                Map.of("upstreamStatus", String.valueOf(upstreamStatus)), request);
    }

    @ExceptionHandler(ResourceAccessException.class)
    public ResponseEntity<AppResponse<Void>> handleUpstreamUnreachable(ResourceAccessException ex,
            HttpServletRequest request) {
        log.warn("Upstream service unreachable: {}", ex.getMessage());
        return isTimeout(ex)
                ? respond(HttpStatus.GATEWAY_TIMEOUT, "Upstream service timed out", Map.of(), request)
                : respond(HttpStatus.SERVICE_UNAVAILABLE, "Upstream service is unavailable", Map.of(), request);
    }

    @ExceptionHandler(RestClientException.class)
    public ResponseEntity<AppResponse<Void>> handleUpstreamFailure(RestClientException ex,
            HttpServletRequest request) {
        log.warn("Upstream call failed: {}", ex.getMessage());
        return respond(HttpStatus.BAD_GATEWAY, "Upstream service call failed", Map.of(), request);
    }

    @ExceptionHandler(TimeoutException.class)
    public ResponseEntity<AppResponse<Void>> handleTimeout(TimeoutException ex, HttpServletRequest request) {
        log.warn("Operation timed out: {}", ex.getMessage());
        return respond(HttpStatus.GATEWAY_TIMEOUT, "The operation timed out", Map.of(), request);
    }

    /** A call made with Java's {@code HttpClient} that took too long. */
    @ExceptionHandler(HttpTimeoutException.class)
    public ResponseEntity<AppResponse<Void>> handleHttpTimeout(HttpTimeoutException ex, HttpServletRequest request) {
        log.warn("HTTP call timed out: {}", ex.getMessage());
        return respond(HttpStatus.GATEWAY_TIMEOUT, "The operation timed out", Map.of(), request);
    }

    @ExceptionHandler(InterruptedException.class)
    public ResponseEntity<AppResponse<Void>> handleInterrupted(InterruptedException ex, HttpServletRequest request) {
        Thread.currentThread().interrupt(); // keep the interrupt flag for the code above us
        log.warn("Request interrupted: {}", ex.getMessage());
        return respond(HttpStatus.INTERNAL_SERVER_ERROR, "The request was interrupted", Map.of(), request);
    }

    /** Failures of {@code CompletableFuture} and {@code Future.get()} are answered as their cause. */
    @ExceptionHandler({ExecutionException.class, CompletionException.class})
    public ResponseEntity<AppResponse<Void>> handleAsyncFailure(Exception ex, HttpServletRequest request) {
        Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
        return switch (cause) {
            case ApiException api -> handleApiException(api, request);
            case TimeoutException timeout -> handleTimeout(timeout, request);
            default -> handleUnexpected(cause, request);
        };
    }

    // ---------------------------------------------------------------- everything else

    @ExceptionHandler(Exception.class)
    public ResponseEntity<AppResponse<Void>> handleException(Exception ex, HttpServletRequest request) {
        return handleUnexpected(ex, request);
    }

    /** Spring Security, jOOQ and {@code @ResponseStatus} exceptions by their status; the rest as 500. */
    protected ResponseEntity<AppResponse<Void>> handleUnexpected(Throwable ex, HttpServletRequest request) {
        KnownExceptions.Mapping known = KnownExceptions.find(ex);
        if (known != null) {
            logFailure(known.status(), ex);
            String message = known.message() != null ? known.message() : ex.getMessage();
            return respond(known.status(), message, Map.of(), request);
        }

        ResponseStatus responseStatus = AnnotatedElementUtils.findMergedAnnotation(ex.getClass(), ResponseStatus.class);
        if (responseStatus != null) {
            logFailure(responseStatus.code(), ex);
            String message = StringUtils.hasText(responseStatus.reason()) ? responseStatus.reason() : ex.getMessage();
            return respond(responseStatus.code(), message, Map.of(), request);
        }

        log.error("Unhandled exception on {}", request.getRequestURI(), ex);
        return respond(HttpStatus.INTERNAL_SERVER_ERROR, UNEXPECTED_ERROR, Map.of(), request);
    }

    // ---------------------------------------------------------------- building responses

    /** Builds the error response. Use it from your own {@code @ExceptionHandler} methods. */
    protected ResponseEntity<AppResponse<Void>> respond(HttpStatusCode status, String message,
            Map<String, String> errors, HttpServletRequest request) {
        return ResponseEntity.status(status).body(AppResponse.error(status, message, errors, request.getRequestURI()));
    }

    /** Every Spring MVC exception handled by the base class ends here: wrap its body in an {@link AppResponse}. */
    @Override
    @NullMarked
    protected ResponseEntity<Object> createResponseEntity(
            @Nullable Object body,
            HttpHeaders headers,
            HttpStatusCode statusCode,
            WebRequest request) {
        if (!(body instanceof AppResponse<?>)) {
            String message = body instanceof ProblemDetail problem && problem.getDetail() != null
                    ? problem.getDetail()
                    : reasonPhrase(statusCode);
            body = AppResponse.error(statusCode, message, Map.of(), path(request));
        }
        return new ResponseEntity<>(body, headers, statusCode);
    }

    private ResponseEntity<Object> validationFailed(Exception ex, Map<String, String> errors,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        AppResponse<Void> body = AppResponse.error(status, "Validation failed", errors, path(request));
        return handleExceptionInternal(ex, body, headers, status, request);
    }

    private static void logFailure(HttpStatusCode status, Throwable ex) {
        if (status.is5xxServerError()) {
            log.error("Request failed with {}", status.value(), ex);
        } else {
            log.debug("Request failed with {}: {}", status.value(), ex.getMessage());
        }
    }

    private static boolean hasCause(Throwable ex, Class<? extends Throwable> type) {
        for (Throwable cause = ex.getCause(); cause != null && cause != ex; cause = cause.getCause()) {
            if (type.isInstance(cause)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isTimeout(Throwable ex) {
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            if (cause instanceof SocketTimeoutException || cause instanceof HttpTimeoutException
                    || cause instanceof TimeoutException) {
                return true;
            }
        }
        return false;
    }

    private static String reasonPhrase(HttpStatusCode status) {
        HttpStatus known = HttpStatus.resolve(status.value());
        return known != null ? known.getReasonPhrase() : "Error";
    }

    private static @Nullable String path(WebRequest request) {
        return request instanceof ServletWebRequest servlet ? servlet.getRequest().getRequestURI() : null;
    }
}
