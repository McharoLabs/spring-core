package tz.co.vodacom.mpesa.b2c.lib.core.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * {@code 408}: the operation took too long and was abandoned.
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
public class RequestTimeoutException extends ApiException {

    public RequestTimeoutException(String message) {
        super(HttpStatus.REQUEST_TIMEOUT, message);
    }

    public RequestTimeoutException(String message, Map<String, ?> errors) {
        super(HttpStatus.REQUEST_TIMEOUT, message, errors);
    }

    public RequestTimeoutException(String message, Throwable cause) {
        super(HttpStatus.REQUEST_TIMEOUT, message, cause);
    }
}
