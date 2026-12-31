package tz.co.vodacom.mpesa.b2c.lib.core.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * {@code 429}: the caller has sent too many requests.
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
public class TooManyRequestsException extends ApiException {

    public TooManyRequestsException(String message) {
        super(HttpStatus.TOO_MANY_REQUESTS, message);
    }

    public TooManyRequestsException(String message, Map<String, ?> errors) {
        super(HttpStatus.TOO_MANY_REQUESTS, message, errors);
    }

    public TooManyRequestsException(String message, Throwable cause) {
        super(HttpStatus.TOO_MANY_REQUESTS, message, cause);
    }
}
