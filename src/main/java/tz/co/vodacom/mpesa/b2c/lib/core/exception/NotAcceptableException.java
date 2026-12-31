package tz.co.vodacom.mpesa.b2c.lib.core.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * {@code 406}: the response cannot be produced in a format the client accepts.
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
public class NotAcceptableException extends ApiException {

    public NotAcceptableException(String message) {
        super(HttpStatus.NOT_ACCEPTABLE, message);
    }

    public NotAcceptableException(String message, Map<String, ?> errors) {
        super(HttpStatus.NOT_ACCEPTABLE, message, errors);
    }

    public NotAcceptableException(String message, Throwable cause) {
        super(HttpStatus.NOT_ACCEPTABLE, message, cause);
    }
}
