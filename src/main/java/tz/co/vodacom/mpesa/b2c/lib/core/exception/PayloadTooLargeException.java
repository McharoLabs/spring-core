package tz.co.vodacom.mpesa.b2c.lib.core.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * {@code 413}: the request body or uploaded file is too large.
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
public class PayloadTooLargeException extends ApiException {

    public PayloadTooLargeException(String message) {
        super(HttpStatus.CONTENT_TOO_LARGE, message);
    }

    public PayloadTooLargeException(String message, Map<String, ?> errors) {
        super(HttpStatus.CONTENT_TOO_LARGE, message, errors);
    }

    public PayloadTooLargeException(String message, Throwable cause) {
        super(HttpStatus.CONTENT_TOO_LARGE, message, cause);
    }
}
