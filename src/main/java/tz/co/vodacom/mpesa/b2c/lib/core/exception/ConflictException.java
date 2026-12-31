package tz.co.vodacom.mpesa.b2c.lib.core.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * {@code 409}: the request conflicts with the current state, such as a duplicate.
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
public class ConflictException extends ApiException {

    public ConflictException(String message) {
        super(HttpStatus.CONFLICT, message);
    }

    public ConflictException(String message, Map<String, ?> errors) {
        super(HttpStatus.CONFLICT, message, errors);
    }

    public ConflictException(String message, Throwable cause) {
        super(HttpStatus.CONFLICT, message, cause);
    }
}
