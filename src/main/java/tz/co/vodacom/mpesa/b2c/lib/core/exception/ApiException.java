package tz.co.vodacom.mpesa.b2c.lib.core.exception;

import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Base of every exception the {@code GlobalExceptionHandler} turns into an {@code AppResponse}:
 * the HTTP status, the message the client sees, and optional per-field errors.
 *
 * <p>Extend it for your own cases:
 *
 * <pre>{@code
 * public class InsufficientBalanceException extends ApiException {
 *     public InsufficientBalanceException() {
 *         super(HttpStatus.UNPROCESSABLE_CONTENT, "Insufficient balance");
 *     }
 * }
 * }</pre>
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
@Getter
public class ApiException extends RuntimeException {

    private final HttpStatus status;

    private final Map<String, String> errors;

    public ApiException(HttpStatus status, String message) {
        this(status, message, Map.of(), null);
    }

    public ApiException(HttpStatus status, String message, Map<String, ?> errors) {
        this(status, message, errors, null);
    }

    public ApiException(HttpStatus status, String message, Throwable cause) {
        this(status, message, Map.of(), cause);
    }

    /** {@code errors} values of any type are sent as text. */
    public ApiException(HttpStatus status, String message, Map<String, ?> errors, Throwable cause) {
        super(message, cause);
        this.status = status;
        this.errors = toText(errors);
    }

    private static Map<String, String> toText(Map<String, ?> errors) {
        if (errors == null || errors.isEmpty()) {
            return Map.of();
        }
        Map<String, String> text = new LinkedHashMap<>();
        errors.forEach((key, value) -> text.put(key, String.valueOf(value)));
        return Map.copyOf(text);
    }
}
