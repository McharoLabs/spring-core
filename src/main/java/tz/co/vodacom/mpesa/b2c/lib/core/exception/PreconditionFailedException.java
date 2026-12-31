package tz.co.vodacom.mpesa.b2c.lib.core.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * {@code 412}: a precondition of the request, such as {@code If-Match}, does not hold.
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
public class PreconditionFailedException extends ApiException {

    public PreconditionFailedException(String message) {
        super(HttpStatus.PRECONDITION_FAILED, message);
    }

    public PreconditionFailedException(String message, Map<String, ?> errors) {
        super(HttpStatus.PRECONDITION_FAILED, message, errors);
    }

    public PreconditionFailedException(String message, Throwable cause) {
        super(HttpStatus.PRECONDITION_FAILED, message, cause);
    }
}
