package tz.co.vodacom.mpesa.b2c.lib.core.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * {@code 404}: the requested resource does not exist.
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
public class ResourceNotFoundException extends ApiException {

    public ResourceNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, message);
    }

    public ResourceNotFoundException(String message, Map<String, ?> errors) {
        super(HttpStatus.NOT_FOUND, message, errors);
    }

    public ResourceNotFoundException(String message, Throwable cause) {
        super(HttpStatus.NOT_FOUND, message, cause);
    }
}
