package tz.co.vodacom.mpesa.b2c.lib.core.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * {@code 429}: the account is locked, for example after too many failed sign-in attempts.
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
public class LockedException extends ApiException {

    public LockedException(String message) {
        super(HttpStatus.TOO_MANY_REQUESTS, message);
    }

    public LockedException(String message, Map<String, ?> errors) {
        super(HttpStatus.TOO_MANY_REQUESTS, message, errors);
    }

    public LockedException(String message, Throwable cause) {
        super(HttpStatus.TOO_MANY_REQUESTS, message, cause);
    }
}
